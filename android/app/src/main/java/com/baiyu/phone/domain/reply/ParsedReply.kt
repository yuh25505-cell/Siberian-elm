package com.baiyu.phone.domain.reply

import com.baiyu.phone.domain.group.GroupOp

/**
 * AI一次回复里拆出来的一条气泡。type 见 MessageType。
 * quoteTs：AI引用回复时，被引用那条消息的时间戳（0 表示没有引用）。
 * name：群聊里这条气泡是哪个成员说的（AI写的成员本名），单聊为空。
 */
data class Bubble(
    val type: String,
    val content: String,
    val extra: String = "",
    val quoteTs: Long = 0L,
    val name: String = ""
)

/** AI对用户转账的回应：收款或拒收。forTs 是那条转账的时间戳（0 表示AI没写）。不产生气泡，只改转账状态。 */
data class TransferAction(val forTs: Long, val accept: Boolean)

/** 群聊里某个成员要抢某个红包（packetTs 是红包消息的时间戳）。不产生气泡，只改红包状态。 */
data class PacketOpen(val name: String, val packetTs: Long)

/** 群聊里某个成员要给某个投票投某个选项（pollTs 是投票消息的时间戳）。不产生气泡，只改投票结果。 */
data class PollVote(val name: String, val pollTs: Long, val choice: String)

/** 一次回复解析后的结果：若干条气泡 + 角色的心声（没有就是 null）+ 对转账的回应 + 群里抢红包 + 群里投票 + 群管理指令。 */
data class ParsedReply(
    val bubbles: List<Bubble>,
    val innerVoice: String?,
    val actions: List<TransferAction> = emptyList(),
    val opens: List<PacketOpen> = emptyList(),
    val votes: List<PollVote> = emptyList(),
    val groupOps: List<GroupOp> = emptyList()
)
