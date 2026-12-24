package com.baiyu.phone.domain

import com.baiyu.phone.common.ImageMark
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.domain.reply.HistoryFormatter
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

/** 记忆互通的设置：链接了哪些聊天、每个聊天带最近几条。 */
data class MemoryLink(val ids: Set<String> = emptySet(), val depth: String = "5")

/**
 * 按聊天单独存的两项设置：记忆互通、时间感知。
 * 都存在 LookStore 的 picks 里，键的第二段是聊天编号，会跟着导出/导入备份走。
 */
object ChatContext {
    const val TIME_PATTERN = "yyyy-MM-dd HH:mm"

    fun linkKey(cid: String) = "link:$cid"
    fun timeOffKey(cid: String) = "notime:$cid"
    fun timeKey(cid: String) = "time:$cid"

    fun decode(raw: String): MemoryLink = runCatching {
        val o = JSONObject(raw)
        val a = o.getJSONArray("ids")
        MemoryLink((0 until a.length()).map { a.getString(it) }.toSet(), o.optString("depth", "5"))
    }.getOrDefault(MemoryLink())

    fun encode(link: MemoryLink): String =
        JSONObject().put("ids", JSONArray(link.ids.toList())).put("depth", link.depth).toString()

    fun parseTime(text: String): Long? = runCatching {
        SimpleDateFormat(TIME_PATTERN, Locale.CHINA).apply { isLenient = false }.parse(text.trim())?.time
    }.getOrNull()

    /** 发给AI的“当前时间”：时间感知开着用真实时间，关了用自定义时间，没填或填错仍用真实时间。 */
    fun now(cid: String): Long {
        val picks = ChatExtras.picks()
        val custom = if (picks[timeOffKey(cid)] == "1") parseTime(picks[timeKey(cid)].orEmpty()) else null
        return custom ?: System.currentTimeMillis()
    }

    /** 记忆互通的附加上下文，拼在系统提示词后面。 */
    suspend fun linked(db: AppDatabase, cid: String): String {
        val link = decode(ChatExtras.picks()[linkKey(cid)].orEmpty())
        val depth = link.depth.toIntOrNull()?.coerceIn(1, 200) ?: 5
        val out = StringBuilder()
        for (id in link.ids) {
            if (id == cid) continue
            val chat = db.characterDao().get(id) ?: continue
            val rows = db.messageDao().recentDone(id, depth).reversed()
            val lines = rows.mapNotNull { line(db, chat.name, chat.myName, it) }
            if (lines.isEmpty()) continue
            out.append("\n## 附加上下文：来自与“").append(chat.name).append("”的最近对话内容 (仅你可见)\n")
            out.append(lines.joinToString("\n")).append("\n")
        }
        return out.toString()
    }

    private suspend fun line(db: AppDatabase, chatName: String, myName: String, m: MessageEntity): String? {
        val (role, raw) = HistoryFormatter.format(listOf(m)).firstOrNull() ?: return null
        val text = ImageMark.strip(raw).replace(Regex("^\\(Timestamp: \\d+\\) "), "")
        val who = when {
            role == "user" -> myName.ifBlank { "我" }
            m.sender.isNotBlank() -> db.characterDao().get(m.sender)?.name ?: chatName
            else -> chatName
        }
        return "  - $who: $text"
    }
}
