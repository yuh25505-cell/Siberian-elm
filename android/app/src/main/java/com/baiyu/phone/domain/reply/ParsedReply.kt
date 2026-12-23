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

/** AI主动打来视频通话（单聊是对方，群聊是某个成员，name 是成员本名，可能为空）。不产生气泡，交给通话功能弹来电。 */
data class CallRequest(val name: String)

/** 一次回复解析后的结果：若干条气泡 + 角色的心声（没有就是 null）+ 对转账的回应 + 群里抢红包 + 群里投票 + 群管理指令 + 打来的通话 + 群通话里加入的成员名 + 对外卖代付的回应。 */
data class ParsedReply(
    val bubbles: List<Bubble>,
    val innerVoice: String?,
    val actions: List<TransferAction> = emptyList(),
    val opens: List<PacketOpen> = emptyList(),
    val votes: List<PollVote> = emptyList(),
    val groupOps: List<GroupOp> = emptyList(),
    val callRequest: CallRequest? = null,
    val callJoins: List<String> = emptyList(),
    val waimai: List<WaimaiAction> = emptyList()
)
