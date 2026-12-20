package com.baiyu.phone.domain.call

/** 通话走到哪一步：OUTGOING 是我打出去、等对方决定接不接；ACTIVE 是已经接通。 */
enum class CallPhase { OUTGOING, ACTIVE }

/** 对方（或某个成员）打来的通话，等我接听或拒绝。requester 是打来的人的名字。 */
data class CallInvite(
    val cid: String,
    val title: String,
    val requester: String,
    val group: Boolean,
    val at: Long
)

/**
 * 一场正在进行的通话。
 * title：单聊是对方的名字，群聊是群名；byUser：是不是我发起的；requester：对方发起时是谁发起的。
 * people：通话里的AI一方（单聊只有一个，群聊是接听了的成员）；userIn：我现在在不在通话里（群里拒绝来电后可以旁观再加入）。
 * lines：到现在为止的每一句话；waiting：对方正在说话（等回复中）；pre：通话前聊天的摘要，每次请求AI都要带上。
 */
data class CallState(
    val cid: String,
    val title: String,
    val group: Boolean,
    val byUser: Boolean,
    val phase: CallPhase,
    val requester: String = "",
    val people: List<CallPerson> = emptyList(),
    val userIn: Boolean = true,
    val startedAt: Long = 0L,
    val lines: List<CallLine> = emptyList(),
    val waiting: Boolean = false,
    val minimized: Boolean = false,
    val pre: String = ""
)
