package com.baiyu.phone.domain.weibo

import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.data.weibo.DmMsg
import com.baiyu.phone.data.weibo.FanChat
import com.baiyu.phone.data.weibo.WeiboStore
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

/** 粉丝私信：生成一批粉丝、让某位粉丝回复。照网页版 generateUserDms / triggerUserDmAiReply。 */
class WeiboDmRunner(private val store: WeiboStore, private val client: ChatClient) {

    private fun me(): Triple<String, String, String> {
        val p = store.value.value.profile
        return Triple(
            p.nickname.ifBlank { "我" },
            p.userProfession.ifBlank { p.profession }.ifBlank { "未设定" },
            p.userPersona.ifBlank { "一个普通的微博用户。" },
        )
    }

    suspend fun generate(more: Boolean, cfg: ApiConfig) {
        val (name, job, persona) = me()
        val count = if (more) "3-4" else "5-8"
        val old = if (more) "# 已有私信 (请生成全新的对话)\n" +
            store.value.value.dms.takeLast(5).joinToString("\n") { it.toJson().toString() } else ""
        val prompt = """
# 任务
你是一个专业的“微博生态模拟器”。请根据用户的微博人设，虚构${count}位不同粉丝/路人，并为每位创作一段【他们单方面发送给用户的】私信。
# 用户信息
- 微博昵称: $name
- 微博职业: $job
- 隐藏人设 (粉丝看不到，但会影响他们的态度): $persona
$old
# 核心规则
1. 私信内容和语气必须与粉丝身份以及用户人设高度相关。
2. 只能包含粉丝发给用户的消息，绝对不要模拟用户回复。
3. 只返回一个JSON数组，每项: {"fanName": "昵称", "fanPersona": "简单描述", "messages": [{"sender": "fan", "text": "内容"}]}
""".trimIndent()
        val list = array(client.complete(cfg, "", listOf("user" to prompt))).mapNotNull { o ->
            val msgs = o.optJSONArray("messages") ?: return@mapNotNull null
            val texts = texts(List(msgs.length()) { msgs.optJSONObject(it) }.filterNotNull())
            val fan = o.optString("fanName").trim()
            if (fan.isEmpty() || texts.isEmpty()) null
            else FanChat(UUID.randomUUID().toString(), fan, o.optString("fanPersona"), texts)
        }
        if (list.isEmpty()) throw IOException("AI没有生成有效的私信")
        store.updateDms { if (more) it + list else list }
    }

    suspend fun reply(chatId: String, cfg: ApiConfig) {
        val chat = store.value.value.dms.firstOrNull { it.id == chatId } ?: return
        val (name, job, persona) = me()
        val history = chat.messages.takeLast(5).joinToString("\n") { "- ${if (it.mine) "我" else chat.name}: ${it.text}" }
        val prompt = """
# 角色扮演任务
你将扮演一个正在和偶像或博主私信的粉丝。
# 你的粉丝人设
- 昵称: "${chat.name}"
- 性格和背景: "${chat.persona}"
# 博主信息
- 微博昵称: $name
- 微博职业: $job
- 隐藏人设: $persona
# 对话历史 (最近5条)
$history
# 回复规则
1. 语气、用词、情绪必须极度符合你的粉丝人设。
2. 回复要有情绪和思考，或向博主提出新问题。
3. 只返回一个JSON数组，可包含3到8条连续消息，每项: {"sender": "fan", "text": "单条内容"}
""".trimIndent()
        val added = texts(array(client.complete(cfg, "", listOf("user" to prompt))))
        if (added.isEmpty()) throw IOException("AI没有写出回复")
        store.updateDms { l -> l.map { if (it.id == chatId) it.copy(messages = it.messages + added) else it } }
    }

    private fun texts(l: List<JSONObject>) =
        l.map { it.optString("text").trim() }.filter { it.isNotEmpty() }.map { DmMsg(false, it) }

    private fun array(raw: String): List<JSONObject> {
        val s = raw.indexOf('[')
        val e = raw.lastIndexOf(']')
        val a = (if (s >= 0 && e > s) runCatching { JSONArray(raw.substring(s, e + 1)) }.getOrNull() else null)
            ?: throw IOException("AI的回复格式不对，请重试")
        return List(a.length()) { a.optJSONObject(it) }.filterNotNull()
    }
}
