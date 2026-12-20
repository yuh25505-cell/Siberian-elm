package com.baiyu.phone.domain.reply

/** AI一次回复里拆出来的一条气泡。type 见 MessageType。 */
data class Bubble(val type: String, val content: String, val extra: String = "")

/** 一次回复解析后的结果：若干条气泡 + 角色的心声（没有就是 null）。 */
data class ParsedReply(val bubbles: List<Bubble>, val innerVoice: String?)
