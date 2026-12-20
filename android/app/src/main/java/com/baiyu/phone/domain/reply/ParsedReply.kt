package com.baiyu.phone.domain.reply

/**
 * AI一次回复里拆出来的一条气泡。type 见 MessageType。
 * quoteTs：AI引用回复时，被引用那条消息的时间戳（0 表示没有引用）。
 */
data class Bubble(
    val type: String,
    val content: String,
    val extra: String = "",
    val quoteTs: Long = 0L
)

/** 一次回复解析后的结果：若干条气泡 + 角色的心声（没有就是 null）。 */
data class ParsedReply(val bubbles: List<Bubble>, val innerVoice: String?)
