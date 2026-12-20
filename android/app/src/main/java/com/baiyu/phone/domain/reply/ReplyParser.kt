package com.baiyu.phone.domain.reply

import com.baiyu.phone.data.entity.MessageType
import org.json.JSONArray
import org.json.JSONObject

/**
 * 把AI回的整段文字拆成气泡。顺序和网页版一致：
 * 1. 去掉代码块标记，取第一个 { 到最后一个 }，按 {chatResponse, innerVoice} 解析
 * 2. 不行就当数组解析，再不行就把里面所有独立的 {...} 都捞出来
 * 3. 都不行，整段当一条文字
 * 收款/拒收转账的指令不变成气泡，单独收进 actions。
 * 群聊（group = true）：每条指令里的 name 是发言的成员本名，记进气泡的 name。
 */
object ReplyParser {

    fun parse(raw: String, characterName: String, group: Boolean = false): ParsedReply {
        var items: List<Any>? = null
        var inner: String? = null

        try {
            val obj = JSONObject(cut(raw))
            val arr = obj.optJSONArray("chatResponse")
            if (arr != null) items = (0 until arr.length()).mapNotNull { arr.opt(it) }
            val iv = obj.optJSONObject("innerVoice")
            if (iv != null) {
                inner = iv.toString()
            } else if (obj.has("thoughts") && obj.has("behavior")) {
                inner = obj.toString()
            }
        } catch (_: Exception) {
            items = null
        }

        if (items.isNullOrEmpty() && inner == null) items = legacy(raw)

        val actions = ArrayList<TransferAction>()
        val bubbles = (items ?: emptyList()).mapNotNull { item ->
            val action = toAction(item)
            if (action != null) {
                actions.add(action)
                null
            } else if (group && item is JSONObject) {
                val who = item.optString("name").trim()
                toBubble(item, who.ifBlank { characterName })?.copy(name = who)
            } else {
                toBubble(item, characterName)
            }
        }
        return ParsedReply(bubbles, if (group) null else inner, actions)
    }

    private fun cut(raw: String): String {
        var s = raw.trim()
            .replace(Regex("^```(json)?\\s*"), "")
            .replace(Regex("```$"), "")
            .trim()
        val first = s.indexOf('{')
        val last = s.lastIndexOf('}')
        if (first != -1 && last > first) s = s.substring(first, last + 1)
        return s
    }

    private fun legacy(raw: String): List<Any> {
        val t = raw.trim()
        if (t.startsWith("[") && t.endsWith("]")) {
            try {
                val arr = JSONArray(t)
                return (0 until arr.length()).mapNotNull { arr.opt(it) }
            } catch (_: Exception) {
            }
        }
        val found = Regex("\\{[^{}]*\\}").findAll(t).mapNotNull {
            try {
                JSONObject(it.value)
            } catch (_: Exception) {
                null
            }
        }.toList()
        if (found.isNotEmpty()) return found
        return listOf(JSONObject().put("type", "text").put("content", raw.trim()))
    }

    private fun toAction(item: Any): TransferAction? {
        if (item !is JSONObject) return null
        return when (item.optString("type")) {
            "accept_transfer" -> TransferAction(item.optLong("for_timestamp"), true)
            "decline_transfer" -> TransferAction(item.optLong("for_timestamp"), false)
            else -> null
        }
    }

    private fun toBubble(item: Any, name: String): Bubble? {
        if (item is String) return item.trim().takeIf { it.isNotEmpty() }?.let { Bubble(MessageType.TEXT, it) }
        if (item !is JSONObject) return null
        val content = item.optString("content").ifBlank { item.optString("message") }.trim()
        return when (item.optString("type", "text").ifBlank { "text" }) {
            "text" -> content.takeIf { it.isNotEmpty() }?.let { Bubble(MessageType.TEXT, it) }
            "voice_message" -> content.takeIf { it.isNotEmpty() }?.let { Bubble(MessageType.VOICE, it) }
            "sticker" -> item.optString("sticker_name").trim().takeIf { it.isNotEmpty() }
                ?.let { Bubble(MessageType.STICKER, it) }
            "ai_image" -> item.optString("description").trim().takeIf { it.isNotEmpty() }
                ?.let { Bubble(MessageType.IMAGE, it) }
            "quote_reply" -> item.optString("reply_content").trim().takeIf { it.isNotEmpty() }
                ?.let { Bubble(MessageType.TEXT, it, "", item.optLong("target_timestamp")) }
            "send_and_recall" -> content.takeIf { it.isNotEmpty() }
                ?.let { Bubble(MessageType.RECALLED, "对方撤回了一条消息", it) }
            "pat_user" -> Bubble(MessageType.PAT, "$name 拍了拍你${item.optString("suffix").trim()}")
            "transfer" -> {
                val amount = Math.round(item.optDouble("amount", 0.0) * 100) / 100.0
                if (amount >= 0.01) {
                    Bubble(MessageType.TRANSFER, item.optString("note").trim(), TransferCodec.encode(amount))
                } else {
                    null
                }
            }
            else -> null
        }
    }
}
