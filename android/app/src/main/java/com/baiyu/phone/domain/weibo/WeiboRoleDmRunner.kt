package com.baiyu.phone.domain.weibo

import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.data.weibo.DmMsg
import com.baiyu.phone.data.weibo.FanChat
import com.baiyu.phone.data.weibo.WeiboStore
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import java.io.IOException
import java.util.UUID

/** 角色的粉丝私信生成。照网页版 generateAndCacheFanDms。DmMsg.mine 在这里表示角色说的话。 */
class WeiboRoleDmRunner(
    private val db: AppDatabase,
    private val store: WeiboStore,
    private val client: ChatClient,
) {
    suspend fun generate(charId: String, more: Boolean, cfg: ApiConfig) {
        val c = db.characterDao().get(charId) ?: throw IOException("找不到这个角色")
        val role = store.value.value.roles[charId]
        val persona = c.aiPersona.ifBlank { "一个普通的角色" }.take(500)
        val instruction = role?.instruction.orEmpty().ifBlank { "无特殊指令" }.take(400)
        val profession = role?.profession.orEmpty().ifBlank { "未设定" }
        val count = if (more) "2-3" else "3-5"
        val old = if (more) "# 已有私信记录 (供你参考，你可以选择延续对话或开启新对话):\n" +
            store.value.value.roleDms[charId].orEmpty().joinToString("\n") { it.toJson().toString() } else ""
        val prompt = """
# 任务
你现在是角色“${c.name}”的社交媒体运营助理。
请根据该角色的【所有信息】，虚构${count}位不同粉丝的私信列表，并为每位粉丝创作一段生动、真实的对话历史。
$old
# 角色信息
- 角色名: ${c.name}
- 公开职业: $profession
- 核心人设 (最高优先级): $persona
- 微博互动准则 (处理私信时需遵守): $instruction
# 核心规则
1. 粉丝多样性: 不同类型的粉丝（狂热粉、事业粉、CP粉、黑粉、路人粉、广告商等）。
2. 对话鲜活度: 避免机械问答，注入情绪和语气，适当使用网络用语、emoji或颜文字，内容多样化。
3. 角色回应: 根据互动准则和人设决定是否回复以及如何回复，可以已读不回。
4. 只返回一个JSON数组，每项: {"fanName": "昵称", "fanPersona": "简单描述", "messages": [{"sender": "fan", "text": "内容"}, {"sender": "char", "text": "内容"}]}
""".trimIndent()
        val raw = client.complete(cfg, "", listOf("user" to prompt))
        val s = raw.indexOf('[')
        val e = raw.lastIndexOf(']')
        val a = (if (s >= 0 && e > s) runCatching { JSONArray(raw.substring(s, e + 1)) }.getOrNull() else null)
            ?: throw IOException("AI的回复格式不对，请重试")
        val list = List(a.length()) { a.optJSONObject(it) }.filterNotNull().mapNotNull { o ->
            val m = o.optJSONArray("messages") ?: return@mapNotNull null
            val msgs = List(m.length()) { m.optJSONObject(it) }.filterNotNull()
                .map { DmMsg(it.optString("sender") == "char", it.optString("text").trim()) }
                .filter { it.text.isNotEmpty() }
            val fan = o.optString("fanName").trim()
            if (fan.isEmpty() || msgs.isEmpty()) null
            else FanChat(UUID.randomUUID().toString(), fan, o.optString("fanPersona"), msgs)
        }
        if (list.isEmpty()) throw IOException("AI没有生成有效的私信")
        store.updateRoleDms(charId) { if (more) it + list else list }
    }
}
