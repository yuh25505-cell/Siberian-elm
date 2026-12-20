package com.baiyu.phone.domain.reply

import org.json.JSONObject

/** 引用回复里被引用的那条消息：谁说的、说了什么（存的是完整原文）。 */
data class Quote(val sender: String, val content: String)

object QuoteCodec {
    fun encode(q: Quote): String = JSONObject().put("s", q.sender).put("c", q.content).toString()

    fun decode(raw: String): Quote? {
        if (raw.isBlank()) return null
        return try {
            val o = JSONObject(raw)
            Quote(o.optString("s"), o.optString("c"))
        } catch (_: Exception) {
            null
        }
    }
}
