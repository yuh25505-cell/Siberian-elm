package com.baiyu.phone.domain

import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.settings.Relation
import com.baiyu.phone.data.settings.RelationStore
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.service.ReplyNotifier
import com.baiyu.phone.service.ReplyService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 拉黑、解除拉黑、双方的好友申请。提示词和流程照网页版。 */
object RelationFlow {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 申请过程中出的错：角色编号和原因，聊天页看到后弹窗。 */
    private val _error = MutableStateFlow<Pair<String, String>?>(null)
    val error: StateFlow<Pair<String, String>?> = _error

    fun clearError() {
        _error.value = null
    }

    fun block(app: BaiyuApp, cid: String) {
        RelationStore.get(app).set(cid, Relation.BLOCKED_BY_USER)
        scope.launch {
            if (app.db.messageDao().busy(cid).first()) ReplyService.stop(app, cid)
            add(app, cid, "user", "[系统提示：你刚刚被用户拉黑了。在对方解除拉黑之前，你无法再主动发起对话，也无法回应。]", MessageType.HINT)
        }
    }

    fun unblock(app: BaiyuApp, cid: String) {
        RelationStore.get(app).set(cid, Relation.FRIEND)
        scope.launch {
            add(app, cid, "user", "[系统提示：用户刚刚解除了对你的拉黑。现在你们可以重新开始对话了。]", MessageType.HINT)
            reply(app, cid)
        }
    }

    fun accept(app: BaiyuApp, cid: String) {
        RelationStore.get(app).set(cid, Relation.FRIEND)
        scope.launch {
            add(app, cid, "user", "[系统提示：用户刚刚通过了你的好友申请。你们现在又可以正常聊天了。]", MessageType.HINT)
            add(app, cid, "user", "我通过了你的好友请求", MessageType.TEXT)
            reply(app, cid)
        }
    }

    fun reject(app: BaiyuApp, cid: String) = RelationStore.get(app).set(cid, Relation.BLOCKED_BY_USER)

    /** 我向拉黑了我的角色发申请，由对方决定通不通过。 */
    fun apply(app: BaiyuApp, cid: String, reason: String) {
        val store = RelationStore.get(app)
        store.set(cid, Relation.PENDING_AI, reason)
        scope.launch {
            try {
                val c = app.db.characterDao().get(cid) ?: return@launch
                val prompt = """
# 你的任务
你现在是角色“${c.name}”。用户之前被你拉黑了，现在TA向你发送了好友申请，希望和好。

# 供你决策的上下文信息:
- **你的角色设定**: ${c.aiPersona}
- **用户发送的申请理由**: “$reason”
- **被拉黑前的最后对话摘要**:
${recent(app, c)}
# 你的唯一指令
根据以上所有信息，你【必须】做出决定，并给出符合你人设、体现出考虑过对方理由的回应。你的回复【必须且只能】是一个JSON对象，格式如下:
{"decision": "accept", "reason": "同意时说的话"}
或
{"decision": "reject", "reason": "拒绝时说的话"}
""".trimIndent()
                val o = ask(app, prompt)
                // 期间备份被覆盖或关系变了就不再改动
                if (store.of(cid).status != Relation.PENDING_AI) return@launch
                val ok = o.optString("decision") == "accept"
                store.set(cid, if (ok) Relation.FRIEND else Relation.BLOCKED_BY_AI)
                val words = o.optString("reason").trim().ifBlank { if (ok) "我通过了你的好友申请。" else "抱歉，我拒绝了你的好友申请。" }
                add(app, cid, "assistant", words, MessageType.TEXT)
                app.db.characterDao().touch(cid, words.take(60), System.currentTimeMillis())
            } catch (e: Exception) {
                store.set(cid, Relation.BLOCKED_BY_AI)
                _error.value = cid to (e.message ?: "网络出错")
            }
        }
    }

    /** 被我拉黑的角色过了冷静期（或我让对方现在申请），主动发好友申请。 */
    fun aiApply(app: BaiyuApp, cid: String) {
        val store = RelationStore.get(app)
        synchronized(this) {
            if (store.of(cid).status != Relation.BLOCKED_BY_USER) return
            store.set(cid, Relation.REFLECTING)
        }
        scope.launch {
            try {
                val c = app.db.characterDao().get(cid) ?: return@launch
                val ids = c.linkedWorldBookIds.split(',').filter { it.isNotBlank() }
                val books = if (ids.isEmpty()) "" else app.db.worldBookDao().getByIds(ids).joinToString("\n\n") { it.content }
                val prompt = """
# 你的任务
你现在是角色“${c.name}”。你之前被用户（你的聊天对象）拉黑了，你们已经有一段时间没有联系了。
现在，你非常希望能够和好。请仔细分析“被拉黑前的对话摘要”，思考一个真诚的、符合你人设、并且针对具体事件的申请理由。
# 你的角色设定
${c.aiPersona}
# 世界观设定
$books
# 被拉黑前的对话摘要
${recent(app, c)}
# 指令格式
你的回复【必须】是一个JSON对象，格式如下：
{"decision": "apply", "reason": "你想对用户说的申请理由"}
""".trimIndent()
                val o = ask(app, prompt)
                if (store.of(cid).status != Relation.REFLECTING) return@launch
                val reason = o.optString("reason").trim()
                if (o.optString("decision") == "apply" && reason.isNotEmpty()) {
                    store.set(cid, Relation.PENDING_USER, reason)
                    app.db.characterDao().touch(cid, "[好友申请] $reason".take(60), System.currentTimeMillis())
                    if (AppState.openChatId != cid) {
                        app.db.characterDao().addUnread(cid)
                        ReplyNotifier(app).done(cid, c.name, "[好友申请] $reason")
                    }
                } else {
                    store.set(cid, Relation.BLOCKED_BY_USER)
                }
            } catch (e: Exception) {
                store.set(cid, Relation.BLOCKED_BY_USER)
                _error.value = cid to (e.message ?: "网络出错")
            }
        }
    }

    private fun reply(app: BaiyuApp, cid: String) {
        if (app.apiSettings.config.value.ready) ReplyService.start(app, cid)
    }

    private suspend fun add(app: BaiyuApp, cid: String, role: String, text: String, type: String) {
        app.db.messageDao().save(MessageEntity(newId(), cid, role, text, MessageStatus.DONE, System.currentTimeMillis(), type))
    }

    private suspend fun recent(app: BaiyuApp, c: CharacterEntity): String =
        app.db.messageDao().recentDone(c.id, 12).reversed()
            .filter { it.type != MessageType.HINT }
            .takeLast(5)
            .joinToString("\n") {
                val who = if (it.role == "user") c.myName.ifBlank { "我" } else c.name
                "$who: ${it.content.take(50)}"
            }
            .ifBlank { "（无有效对话记录）" }

    private suspend fun ask(app: BaiyuApp, prompt: String): JSONObject {
        val cfg = app.apiSettings.config.value
        check(cfg.ready) { "还没设置接口" }
        val raw = ChatClient().complete(cfg, "", listOf("user" to prompt))
        return JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1))
    }
}
