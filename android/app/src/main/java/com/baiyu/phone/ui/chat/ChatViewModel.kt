package com.baiyu.phone.ui.chat

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import com.baiyu.phone.common.Remark
import com.baiyu.phone.data.files.ChatImage
import com.baiyu.phone.data.lovers.LoversStore
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.entity.StickerEntity
import com.baiyu.phone.domain.BorrowCard
import com.baiyu.phone.domain.RedPacketFlow
import com.baiyu.phone.domain.group.GroupAdminFlow
import com.baiyu.phone.domain.group.GroupMeta
import com.baiyu.phone.domain.group.GroupOpKind
import com.baiyu.phone.domain.reply.Quote
import com.baiyu.phone.domain.reply.QuoteCodec
import com.baiyu.phone.domain.reply.RedPacket
import com.baiyu.phone.domain.reply.RedPacketCodec
import com.baiyu.phone.service.ReplyService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChatViewModel(private val app: BaiyuApp, private val cid: String) : ViewModel() {

    private val repo = app.repository
    private val adminFlow = GroupAdminFlow(app.db)

    val messages = repo.messages(cid).cachedIn(viewModelScope)

    private val character = app.characters.observe(cid)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val busy = repo.isBusy(cid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** 是不是群聊。 */
    val isGroup = character
        .map { it?.isGroup ?: false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** 群成员：编号 对 角色。单聊时是空的；已经被删掉的角色不在里面。 */
    val members = combine(character, app.characters.everyone()) { c, all ->
        val ids = if (c != null && c.isGroup) {
            c.members.split(',').filter { it.isNotBlank() }.toSet()
        } else {
            emptySet()
        }
        all.filter { it.id in ids }.associateBy { it.id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap<String, CharacterEntity>())

    /** 群成员的本名列表（发专属红包选接收人用）。 */
    val memberNames = members
        .map { m -> m.values.map { it.name } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<String>())

    /** 群里的管理信息：群主、管理员、禁言、头衔、群昵称。 */
    val groupMeta = character
        .map { GroupMeta.decode(it?.groupMeta.orEmpty()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GroupMeta())

    /** 群公告。 */
    val announcement = character
        .map { it?.groupAnnouncement.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    /** 我在这个聊天里的名字（默认“我”）。 */
    val myName = character
        .map { c -> c?.myName?.takeIf { it.isNotBlank() } ?: "我" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "我")

    /**
     * 标题：平时是备注名或角色名（群聊是“群名(人数)”，人数含我自己）；
     * 等待回复时显示“对方正在输入...”（群聊“成员正在输入...”），线下模式显示“对方正在赴约中...”。
     */
    val title = combine(character, repo.isBusy(cid), LookStore.get(app).value) { c, b, looks ->
        when {
            c == null -> ""
            b && c.offlineEnabled -> "对方正在赴约中..."
            b && c.isGroup -> "成员正在输入..."
            b -> "对方正在输入..."
            c.isGroup -> "${c.name}(${c.members.split(',').count { it.isNotBlank() } + 1})"
            else -> Remark.of(looks.picks, c)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    /** 全部心声，新的在前。 */
    val status = app.db.messageDao().latestStatus(cid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val innerVoices = repo.innerVoices(cid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 我的表情和分类，给输入框下面的表情面板用。 */
    val stickers = app.stickers.user()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stickerCategories = app.stickers.categories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 手动总结模式下，对话已达到设定条数、该提醒用户了。 */
    val summaryDue = character
        .map { it?.summaryDue ?: false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** 正在引用的那条消息（输入框上方显示预览条）。 */
    private val _replyTo = MutableStateFlow<MessageEntity?>(null)
    val replyTo: StateFlow<MessageEntity?> = _replyTo

    fun apiReady(): Boolean = app.apiSettings.config.value.ready

    fun characterName(): String = character.value?.name.orEmpty()

    private fun me(): String = character.value?.myName?.takeIf { it.isNotBlank() } ?: "我"

    /** 一条消息是谁说的：我自己、群里的某个成员（认不出就叫“成员”）、或单聊里的角色。 */
    fun senderName(m: MessageEntity): String {
        val c = character.value
        return when {
            m.role == "user" -> c?.myName?.takeIf { it.isNotBlank() } ?: "我"
            c?.isGroup == true -> members.value[m.sender]?.name ?: "成员"
            else -> c?.name.orEmpty()
        }
    }

    fun markRead() {
        viewModelScope.launch { app.characters.markRead(cid) }
    }

    fun quote(m: MessageEntity) {
        _replyTo.value = m
    }

    fun cancelQuote() {
        _replyTo.value = null
    }

    /** 只把消息放进聊天，不会让AI回复（和网页版一样，要点“等待回复”）。 */
    fun send(text: String) {
        viewModelScope.launch {
            val q = _replyTo.value
                ?.let { QuoteCodec.encode(Quote(senderName(it), it.content)) }
                .orEmpty()
            repo.addUserMessage(cid, text, q)
            _replyTo.value = null
        }
    }

    /** 发表情：消息里记名字（给AI看）和图片来源（给自己看）。 */
    fun sendSticker(s: StickerEntity) {
        viewModelScope.launch { repo.addUserItem(cid, MessageType.STICKER, s.name, s.source) }
    }

    /** 发照片：和网页版一样，用文字描述照片内容。 */
    fun sendPhoto(description: String) {
        viewModelScope.launch { repo.addUserItem(cid, MessageType.IMAGE, description) }
    }

    /** 发相册里的真实照片；读不出来时调用 onFail。 */
    fun sendImage(uri: Uri, onFail: () -> Unit) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) { ChatImage.save(app, uri) }
            if (path == null) onFail() else repo.addUserItem(cid, MessageType.IMAGE, "照片", path)
        }
    }

    fun sendVoice(text: String) {
        viewModelScope.launch { repo.addUserItem(cid, MessageType.VOICE, text) }
    }

    /** 邀请对方开启情侣空间。 */
    fun inviteLovers() {
        viewModelScope.launch {
            repo.addUserItem(cid, MessageType.LOVERS_INVITE, "我向你发出了一个情侣空间邀请", "pending")
        }
    }

    /** 回应对方的情侣空间邀请。 */
    fun respondInvite(m: MessageEntity, accept: Boolean) {
        viewModelScope.launch {
            app.db.messageDao().setExtra(m.id, if (accept) "accepted" else "rejected")
            if (accept) LoversStore.get(app).open(cid)
        }
    }

    /** 我的钱包余额。 */
    val balance: StateFlow<Double> = app.wallet.balance

    /** 拍一拍：suffix 可以是空的。 */
    fun pat(suffix: String) {
        val name = characterName()
        if (name.isBlank()) return
        viewModelScope.launch { repo.addUserPat(cid, name, suffix) }
    }

    /** 群里拍一拍某个成员（点他的头像）。 */
    fun patMember(memberId: String, suffix: String) {
        val member = members.value[memberId] ?: return
        val shown = groupMeta.value.nick(memberId, member.name)
        viewModelScope.launch { repo.addGroupPat(cid, me(), shown, member.name, suffix) }
    }

    /** 转账给对方；余额不够时调用 onNoMoney。 */
    fun sendTransfer(amount: Double, note: String, onNoMoney: () -> Unit) {
        viewModelScope.launch { if (!repo.sendTransfer(cid, amount, note)) onNoMoney() }
    }

    /** 处理对方发来的转账：accept 为 true 是收款，false 是退还。 */
    fun respondTransfer(m: MessageEntity, accept: Boolean) {
        viewModelScope.launch { repo.respondTransfer(cid, m, accept) }
    }

    /** 群里发红包。祝福语空的话用网页版的默认祝福语。 */
    fun sendRedPacket(kind: String, total: Double, count: Int, receiver: String, greeting: String) {
        val text = greeting.trim().ifBlank {
            if (kind == RedPacketCodec.DIRECT) "给你准备了一个红包" else "恭喜发财，大吉大利！"
        }
        val p = RedPacket(kind, total, count, receiver, me())
        viewModelScope.launch { repo.sendRedPacket(cid, p, text) }
    }

    /** 领红包：结果为 null 表示没领到（已被领完等）。 */
    fun claimRedPacket(m: MessageEntity, onDone: (RedPacketFlow.Result?) -> Unit) {
        viewModelScope.launch { onDone(repo.claimRedPacket(cid, m, me())) }
    }

    /** 群里发起投票。 */
    fun sendPoll(question: String, options: List<String>) {
        viewModelScope.launch { repo.sendPoll(cid, question, options, me()) }
    }

    /** 群里投票（改选也行）。 */
    fun votePoll(m: MessageEntity, choice: String) {
        viewModelScope.launch { repo.votePoll(cid, m, me(), choice) }
    }

    /** 群里结束投票。 */
    fun endPoll(m: MessageEntity) {
        viewModelScope.launch { repo.endPoll(cid, m) }
    }

    /** 保存群公告（只有群主和管理员能成功）。 */
    fun saveAnnouncement(text: String) {
        viewModelScope.launch { adminFlow.byUser(cid, GroupOpKind.NOTICE, null, text = text) }
    }

    fun requestReply() = ReplyService.start(app, cid)

    /** 重新生成：删掉AI最后一轮回复再让它重回。最后一条不是AI发的就调用 onEmpty。 */
    fun reroll(onEmpty: () -> Unit) {
        viewModelScope.launch {
            if (repo.removeLastAiTurn(cid)) ReplyService.start(app, cid) else onEmpty()
        }
    }

    fun edit(id: String, text: String) {
        viewModelScope.launch {
            repo.edit(cid, id, text)
            BorrowCard.afterEdit(app.db, cid, id, text)
        }
    }

    fun delete(ids: Set<String>) {
        viewModelScope.launch { repo.delete(cid, ids) }
    }

    fun recall(m: MessageEntity, onTooLate: () -> Unit) {
        viewModelScope.launch { if (!repo.recall(cid, m)) onTooLate() }
    }

    fun clearInnerVoices() {
        viewModelScope.launch { repo.clearInnerVoices(cid) }
    }

    fun acknowledgeSummaryDue() {
        viewModelScope.launch { app.summaryRunner.acknowledge(cid) }
    }

    fun stop() = ReplyService.stop(app, cid)
}
