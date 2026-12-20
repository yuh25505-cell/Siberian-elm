package com.baiyu.phone.domain.reply

import org.json.JSONObject

/** 一条心声：服装、行为、心声、坏心思。 */
data class InnerVoice(
    val clothing: String,
    val behavior: String,
    val thoughts: String,
    val naughty: String
)

object InnerVoiceCodec {
    /** 心声在数据库里存的是AI回的那段 JSON 文字，缺哪项就当空。读不出来返回 null。 */
    fun decode(json: String): InnerVoice? = try {
        val o = JSONObject(json)
        InnerVoice(
            clothing = o.optString("clothing").trim(),
            behavior = o.optString("behavior").trim(),
            thoughts = o.optString("thoughts").trim(),
            naughty = o.optString("naughtyThoughts").trim()
        )
    } catch (_: Exception) {
        null
    }
}
