package com.baiyu.phone.domain.lovers

import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.lovers.Act
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** 恋人空间的AI请求：回情书、回答问题、评论说说和照片、写日记、番茄钟鼓励。 */
class LoversRunner(private val client: ChatClient) {

    suspend fun replyLetter(cfg: ApiConfig, c: CharacterEntity, letter: String): String =
        ask(cfg, c, "用户刚刚在情侣空间给你写了一封情书，内容是：“$letter”。请你根据人设给用户写一封回信。只输出回信正文。")

    suspend fun answer(cfg: ApiConfig, c: CharacterEntity, question: String): String =
        ask(cfg, c, "用户在情侣空间向你提了一个问题：“$question”。请你根据人设回答。只输出回答内容。")

    suspend fun comment(cfg: ApiConfig, c: CharacterEntity, moment: String): String =
        ask(cfg, c, "用户刚刚在情侣空间发了一条说说：“$moment”。请你根据人设写一条简短评论。只输出评论内容。")

    suspend fun photo(cfg: ApiConfig, c: CharacterEntity, description: String, comment: String): String =
        ask(cfg, c, "用户评论了情侣空间的一张照片。照片描述：“$description”。用户的评论：“$comment”。请你根据人设针对照片和评论回应。只输出回应内容。")

    suspend fun focus(cfg: ApiConfig, c: CharacterEntity, task: String, scene: String): String =
        ask(cfg, c, "用户正在和你一起进行番茄钟专注，任务是“$task”，$scene。请你根据人设说一句简短的鼓励。只输出这句话。")

    /** 番茄钟暂停休息时的闲聊。history 是这次休息已经说过的话。 */
    suspend fun rest(cfg: ApiConfig, c: CharacterEntity, task: String, history: List<String>): String =
        ask(
            cfg, c,
            "你正在陪用户番茄钟专注，任务是“$task”，现在是休息时间。可以聊刚才的任务、关心累不累、随便闲聊或撒娇。\n" +
                "休息聊天记录：\n${history.takeLast(20).joinToString("\n")}\n请接着说一两句。只输出你要说的话。"
        )

    /** 返回 (心情表情, 日记正文)。 */
    suspend fun diary(cfg: ApiConfig, c: CharacterEntity, day: String, mood: String, text: String): Pair<String, String> {
        val raw = ask(
            cfg, c,
            "用户在情侣空间写了 $day 的日记。心情：$mood；内容：“$text”。请你根据人设也写一篇你自己这天的心情日记。" +
                "只输出JSON：{\"emoji\":\"一个emoji\",\"diary\":\"日记内容\"}"
        )
        val s = raw.indexOf('{')
        val e = raw.lastIndexOf('}')
        val o = if (s >= 0 && e > s) runCatching { JSONObject(raw.substring(s, e + 1)) }.getOrNull() else null
        val body = o?.optString("diary")?.trim().orEmpty()
        if (body.isEmpty()) throw IOException("AI返回的格式不对")
        return o?.optString("emoji").orEmpty().ifBlank { "😊" } to body
    }

    /** 生成对方今天的手机生活记录。 */
    suspend fun footprint(cfg: ApiConfig, c: CharacterEntity): List<Act> {
        val raw = ask(
            cfg, c,
            "请按你的人设生成你今天一整天(0点到23点，起床时间按人设定)的手机使用和生活记录，按时间顺序，内容多样。" +
                "只输出JSON数组，每项：{\"time\":\"HH:mm\",\"description\":\"活动描述\",\"duration\":\"持续时长，可空\",\"icon\":\"一个emoji\"}。" +
                "看电影、吃饭、购物这类活动可以随机附带小剧场字段 \"card\":{\"title\":\"票根或小票的标题\",\"lines\":[\"一行内容\",\"品名 x1|￥28.00\"]}，不需要每条都有。"
        )
        val s = raw.indexOf('[')
        val e = raw.lastIndexOf(']')
        val a = if (s >= 0 && e > s) runCatching { JSONArray(raw.substring(s, e + 1)) }.getOrNull() else null
        val list = (0 until (a?.length() ?: 0)).mapNotNull { i ->
            val o = a?.optJSONObject(i) ?: return@mapNotNull null
            val time = o.optString("time").trim().padStart(5, '0')
            val text = o.optString("description").trim()
            if (text.isEmpty()) null else Act(time, text, o.optString("duration").trim(), o.optString("icon").trim().ifBlank { "📱" }, skit(o.optJSONObject("card")))
        }.sortedBy { it.time }
        if (list.isEmpty()) throw IOException("AI返回的格式不对")
        return list
    }

    /** 小剧场存成多行文字：第一行标题，后面是内容。 */
    private fun skit(o: JSONObject?): String {
        val title = o?.optString("title")?.trim().orEmpty()
        val lines = o?.optJSONArray("lines")
        if (title.isEmpty() || lines == null) return ""
        return (listOf(title) + (0 until lines.length()).map { lines.optString(it).trim() }.filter { it.isNotEmpty() })
            .joinToString("\n")
    }

    private suspend fun ask(cfg: ApiConfig, c: CharacterEntity, task: String): String {
        val system = """
你扮演“${c.name}”，和用户是情侣。
你的人设：${c.aiPersona}
用户（${c.myName.ifBlank { "我" }}）的人设：${c.myPersona}
""".trimIndent()
        val text = client.complete(cfg, system, listOf("user" to task)).trim()
        if (text.isEmpty()) throw IOException("对方没有回应")
        return text
    }
}
