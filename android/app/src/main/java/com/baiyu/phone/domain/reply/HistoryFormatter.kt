package com.baiyu.phone.domain.reply

import com.baiyu.phone.common.ImageMark
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageType

/**
 * 把数据库里的消息整理成发给AI的聊天记录。写法照网页版：每条前面带时间戳，
 * 引用回复写成“(回复 某人 的消息: "原文"): 内容”。同一方连着说的多条会合并成一条。
 * 群聊时传入 names（成员编号 → 本名），成员说的每条前面会标上【本名】，让AI分得清谁说了什么。
 */
object HistoryFormatter {

    fun format(rows: List<MessageEntity>, names: Map<String, String>? = null): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        for (m in rows) {
            val (role, plain) = one(m) ?: continue
            if (plain.isBlank()) continue
            val text = if (names != null && role == "assistant" && m.sender.isNotBlank()) {
                "【${names[m.sender] ?: "成员"}】$plain"
            } else {
                plain
            }
            val last = out.lastOrNull()
            if (last != null && last.first == role) {
                out[out.lastIndex] = role to (last.second + "\n" + text)
            } else {
                out.add(role to text)
            }
        }
        return out
    }

    private fun one(m: MessageEntity): Pair<String, String>? {
        val ts = "(Timestamp: ${m.createdAt}) "
        val fromUser = m.role == "user"
        return when (m.type) {
            MessageType.TEXT -> m.role to (ts + textWithQuote(m))
            MessageType.OFFLINE -> m.role to m.content
            MessageType.VOICE -> m.role to (
                ts + if (fromUser) "[用户发来一条语音消息，内容是：'${m.content}']" else "[语音消息：${m.content}]"
                )
            MessageType.STICKER -> m.role to (
                ts + if (fromUser) "[用户发送了一个表情: ${m.content}]" else "[表情包：${m.content}]"
                )
            MessageType.IMAGE -> m.role to (
                ts + when {
                    fromUser && m.extra.startsWith("/") -> "[用户发来一张照片]" + ImageMark.wrap(m.extra)
                    fromUser -> "[你收到了一张用户描述的照片，内容是：'${m.content}']"
                    else -> "[图片：${m.content}]"
                }
                )
            MessageType.NAI_IMAGE -> m.role to (ts + "[NovelAI图片: ${m.content}]")
            MessageType.NARRATIVE -> m.role to (ts + "[旁白：${m.content}]")
            MessageType.RECALLED -> "user" to recalledNotice(m)
            MessageType.PAT -> "user" to m.extra.ifBlank { "[系统提示：${m.content}]" }
            MessageType.TRANSFER -> transfer(m, ts)
            MessageType.WAIMAI -> waimai(m, ts)
            MessageType.RED_PACKET -> redPacket(m, ts)
            MessageType.POLL -> poll(m, ts)
            MessageType.HINT -> "user" to m.content
            MessageType.STATUS -> m.role to (ts + m.content)
            MessageType.KK_ITEM -> m.role to (ts + m.content)
            MessageType.LOVERS_INVITE -> m.role to (ts + invite(m))
            else -> null
        }
    }

    /** 外卖代付：用户发起且还没处理的，让AI用时间戳回应；处理完的告诉AI结果。 */
    private fun waimai(m: MessageEntity, ts: String): Pair<String, String>? {
        val w = WaimaiCodec.decode(m.extra) ?: return null
        val what = "商品是“${m.content}”，金额是 ${WaimaiCodec.money(w.amount)} 元"
        val state = when (w.status) {
            WaimaiCodec.PAID -> "已由 ${w.paidBy} 付款。"
            WaimaiCodec.REJECTED -> "已被拒绝。"
            else -> ""
        }
        return if (m.role == "user") {
            val ask = state.ifEmpty { "请你决策并使用 waimai_response 指令回应。" }
            "user" to "$ts[系统提示：用户于时间戳 ${m.createdAt} 发起了外卖代付请求，$what。$ask]"
        } else {
            "assistant" to "$ts[发起了外卖代付请求（时间戳 ${m.createdAt}），$what。${state.ifEmpty { "等待付款。" }}]"
        }
    }

    /** 群里的红包：告诉AI谁发的、什么类型、多少钱、祈福语、红包的时间戳（AI抢红包要用）。领取情况见提示词里的“当前红包状态”。 */
    private fun redPacket(m: MessageEntity, ts: String): Pair<String, String>? {
        val p = RedPacketCodec.decode(m.extra) ?: return null
        val kind = if (p.kind == RedPacketCodec.DIRECT) {
            "专属红包(只有 ${p.receiver} 能领)"
        } else {
            "拼手气红包(共 ${p.count} 个)"
        }
        val who = if (m.role == "user") "用户 (${p.sender})" else p.sender
        return m.role to (
            ts + "[$who 发了一个$kind，总金额 ${RedPacketCodec.money(p.total)} 元，" +
                "祝福语：${m.content}。红包时间戳：${m.createdAt}]"
            )
    }

    /**
     * 群里的投票，照网页版：用户发起的告诉AI“你可以用 vote 指令参与”，成员发起的只告诉问题和选项。
     * 多写了投票的时间戳，AI投票指令里要用。
     */
    private fun poll(m: MessageEntity, ts: String): Pair<String, String>? {
        val p = PollCodec.decode(m.extra) ?: return null
        return if (m.role == "user") {
            "user" to (
                ts + "[系统提示：用户 (${p.sender}) 发起了一个投票。问题：“${p.question}”, " +
                    "选项：${PollCodec.optionsText(p)}。你可以使用 'vote' 指令参与投票。]"
                )
        } else {
            "assistant" to (
                ts + "[发起了一个投票。问题：“${p.question}”, 选项：${PollCodec.optionsText(p)}。]"
                )
        }
    }

    /**
     * 转账：退款卡片不单独说（原来那条转账的状态里已经写了）。
     * 用户发来还没处理的转账，要让AI用时间戳回应；处理完的，告诉AI结果。
     */
    private fun transfer(m: MessageEntity, ts: String): Pair<String, String>? {
        val info = TransferCodec.decode(m.extra) ?: return null
        if (info.refund) return null
        val amount = TransferCodec.money(info.amount)
        val note = m.content.ifBlank { "无" }
        return if (m.role == "user") {
            "user" to when (info.status) {
                TransferStatus.ACCEPTED ->
                    "$ts[系统提示：用户向你转账${amount}元，备注：$note。你已经接受了这笔转账。]"
                TransferStatus.DECLINED ->
                    "$ts[系统提示：用户向你转账${amount}元，备注：$note。你已经拒收并退还了这笔转账。]"
                else ->
                    "$ts[系统提示：你于时间戳 ${m.createdAt} 收到了来自用户的转账: ${amount}元, 备注: $note。" +
                        "请你决策并使用 'accept_transfer' 或 'decline_transfer' 指令回应。]"
            }
        } else {
            "assistant" to when (info.status) {
                TransferStatus.ACCEPTED -> "$ts[你向用户转账${amount}元，备注：$note。用户已接受。]"
                TransferStatus.DECLINED -> "$ts[你向用户转账${amount}元，备注：$note。用户拒绝并退还了。]"
                else -> "$ts[你向用户发起了转账：${amount}元，备注：$note。等待用户回应。]"
            }
        }
    }

    private fun invite(m: MessageEntity): String {
        val state = when (m.extra) {
            "accepted" -> "已接受"
            "rejected" -> "已拒绝"
            else -> "还没回应"
        }
        return if (m.role == "user") "[系统提示：用户向你发出了情侣空间邀请（$state）]" else "[你向用户发出了情侣空间邀请（$state）]"
    }

    private fun textWithQuote(m: MessageEntity): String {
        val q = QuoteCodec.decode(m.extra) ?: return m.content
        return "(回复 ${q.sender} 的消息: \"${q.content}\"): ${m.content}"
    }

    /** 自己撤回的，AI只知道有这回事；AI自己说了又撤回的，AI记得原话。 */
    private fun recalledNotice(m: MessageEntity): String =
        if (m.content.startsWith("你撤回")) {
            "[系统提示：用户撤回了一条消息。你不知道内容是什么，只需知道这个事件即可。]"
        } else {
            "[系统提示：你刚刚说了一句“${m.extra}”，但立刻就撤回了它。]"
        }
}
