package com.baiyu.phone.domain.call

import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.settings.ApiSettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * 通话的总管，整个应用只有一个：同一时间只能有一场通话或一个来电。
 * 界面只看 state（正在进行的通话）、invite（来电）、notice（呼叫失败之类的提示），
 * 拨出、接听、拒绝、说话、重说、加入、挂断都从这里走。联网和写数据库交给 CallRunner。
 * startReply：挂断后让对方在聊天里总结通话，由外面传进来（启动后台回复）。
 */
class CallController(
    private val db: AppDatabase,
    private val api: ApiSettingsStore,
    private val runner: CallRunner,
    private val startReply: (String) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var spectateCid: String? = null

    private val _state = MutableStateFlow<CallState?>(null)
    val state: StateFlow<CallState?> = _state.asStateFlow()

    private val _invite = MutableStateFlow<CallInvite?>(null)
    val invite: StateFlow<CallInvite?> = _invite.asStateFlow()

    /** 标题和内容：呼叫失败等需要弹出来告诉用户的话。 */
    private val _notice = MutableStateFlow<Pair<String, String>?>(null)
    val notice: StateFlow<Pair<String, String>?> = _notice.asStateFlow()

    fun dismissNotice() {
        _notice.value = null
    }

    fun setMinimized(on: Boolean) = _state.update { it?.copy(minimized = on) }

    /** 我打出去：单聊等对方决定接不接，群聊等每个成员决定加不加入。 */
    fun start(cid: String) {
        if (_state.value != null || _invite.value != null) return
        job = scope.launch {
            val c = db.characterDao().get(cid) ?: return@launch
            val cfg = api.config.value
            if (!cfg.ready) {
                _notice.value = "呼叫失败" to "API未配置，无法发起通话。"
                return@launch
            }
            val members = membersOf(c)
            val pre = runner.preContext(c, members)
            _state.value = CallState(cid, c.name, c.isGroup, true, CallPhase.OUTGOING, pre = pre)
            try {
                val people = if (c.isGroup) {
                    runner.decideGroup(c, members, cfg, pre).map { CallPerson(it.id, it.name) }
                        .ifEmpty { throw IllegalStateException("群里没有人接听你的通话邀请。") }
                } else {
                    if (!runner.decideSingle(c, cfg, pre)) throw IllegalStateException("对方拒绝了你的视频通话请求。")
                    listOf(CallPerson(c.id, c.name))
                }
                begin(CallState(cid, c.name, c.isGroup, true, CallPhase.ACTIVE, "", people, true, now(), emptyList(), true, false, pre))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = null
                _notice.value = "呼叫失败" to (e.message ?: "网络出错")
            }
        }
    }

    /** 呼叫中点“取消”。 */
    fun cancelOutgoing() {
        if (_state.value?.phase != CallPhase.OUTGOING) return
        job?.cancel()
        _state.value = null
    }

    /** 回复里有人打来通话（requester 为空表示不是来电）或群里有成员加入通话（joins 是成员编号）。 */
    fun onAiCall(cid: String, requester: String, joins: List<String>) {
        scope.launch {
            val c = db.characterDao().get(cid) ?: return@launch
            if (_state.value != null) return@launch
            if (requester.isNotBlank()) {
                if (_invite.value != null) return@launch
                val inv = CallInvite(cid, c.name, requester, c.isGroup, now())
                _invite.value = inv
                delay(INVITE_MS)
                if (_invite.value?.at == inv.at) _invite.value = null
            } else if (c.isGroup && spectateCid == cid && joins.isNotEmpty()) {
                spectateCid = null
                val people = joins.mapNotNull { db.characterDao().get(it) }.map { CallPerson(it.id, it.name) }
                if (people.isEmpty()) return@launch
                val pre = runner.preContext(c, membersOf(c))
                begin(CallState(cid, c.name, true, false, CallPhase.ACTIVE, people.first().name, people, false, now(), emptyList(), true, false, pre))
            }
        }
    }

    /** 接听来电。群聊里只有发起的那位成员先在通话里。 */
    fun accept() {
        val inv = _invite.value ?: return
        _invite.value = null
        if (_state.value != null) return
        scope.launch {
            val c = db.characterDao().get(inv.cid) ?: return@launch
            val members = membersOf(c)
            val pre = runner.preContext(c, members)
            val people = if (c.isGroup) {
                listOfNotNull(members.firstOrNull { it.name == inv.requester } ?: members.firstOrNull())
                    .map { CallPerson(it.id, it.name) }
            } else {
                listOf(CallPerson(c.id, c.name))
            }
            spectateCid = null
            begin(CallState(inv.cid, c.name, c.isGroup, false, CallPhase.ACTIVE, inv.requester, people, true, now(), emptyList(), true, false, pre))
        }
    }

    /**
     * 拒绝来电：单聊记一句“我拒绝了你的视频通话请求。”让对方知道；
     * 群聊告诉成员们“用户拒绝了，但你们可以自己开始”，成员们这次回复里可以决定加入，我之后能点“加入通话”。
     */
    fun decline() {
        val inv = _invite.value ?: return
        _invite.value = null
        scope.launch {
            val text = if (inv.group) {
                spectateCid = inv.cid
                "[系统提示：用户拒绝了通话邀请，但你们可以自己开始。请你们各自决策是否加入。]"
            } else {
                "我拒绝了你的视频通话请求。"
            }
            db.messageDao().save(
                MessageEntity(newId(), inv.cid, "user", text, MessageStatus.DONE, now(), MessageType.HINT, "", "")
            )
            startReply(inv.cid)
        }
    }

    /** 我在通话里说一句话；对方说话时（waiting）不接受。 */
    fun speak(text: String) {
        val t = text.trim()
        val s = _state.value ?: return
        if (t.isEmpty() || s.phase != CallPhase.ACTIVE || s.waiting) return
        _state.update { it?.copy(lines = if (it.userIn) it.lines + CallLine("user", t) else it.lines, waiting = true) }
        job = scope.launch { reply() }
    }

    /** 旁观时点“加入通话”：成员们会收到“用户加入了通话”。 */
    fun join() {
        val s = _state.value ?: return
        if (s.userIn || s.waiting) return
        _state.update { it?.copy(userIn = true) }
        speak("[系统提示：用户加入了通话]")
    }

    /** 重说：删掉我最后一句话之后对方说的所有话，让对方重新说。 */
    fun reroll() {
        val s = _state.value ?: return
        if (s.phase != CallPhase.ACTIVE || s.waiting) return
        val last = s.lines.indexOfLast { it.role == "user" }
        _state.update { it?.copy(lines = if (last >= 0) it.lines.subList(0, last + 1) else emptyList(), waiting = true) }
        job = scope.launch { reply() }
    }

    /** 挂断：保存记录、聊天里记一句通话结束，然后让对方在聊天里总结通话。 */
    fun hangUp() {
        val s = _state.value ?: return
        if (s.phase == CallPhase.OUTGOING) {
            cancelOutgoing()
            return
        }
        job?.cancel()
        _state.value = null
        scope.launch {
            runner.finish(s, now())
            startReply(s.cid)
        }
    }

    private fun begin(s: CallState) {
        _state.value = s
        job = scope.launch { reply() }
    }

    /** 让对方说一句（单聊一句，群聊这一轮各成员一句）。出错时像网页版一样把错误当成一句话放进通话里。 */
    private suspend fun reply() {
        val s = _state.value ?: return
        val add: List<CallLine> = try {
            val cfg = api.config.value
            val c = db.characterDao().get(s.cid) ?: throw IllegalStateException("角色已经不存在")
            if (s.group) {
                val members = s.people.mapNotNull { db.characterDao().get(it.id) }
                runner.speakGroup(c, members, cfg, s).map { (name, text) -> CallLine("assistant", "$name: $text") }
            } else {
                listOf(CallLine("assistant", runner.speakSingle(c, cfg, s)))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            listOf(CallLine("assistant", "[ERROR: ${e.message ?: "网络出错"}]"))
        }
        _state.update { it?.copy(lines = it.lines + add, waiting = false) }
    }

    private suspend fun membersOf(c: CharacterEntity): List<CharacterEntity> =
        if (!c.isGroup) emptyList()
        else c.members.split(',').filter { it.isNotBlank() }.mapNotNull { db.characterDao().get(it) }

    private fun now() = System.currentTimeMillis()

    private companion object {
        const val INVITE_MS = 60_000L
    }
}
