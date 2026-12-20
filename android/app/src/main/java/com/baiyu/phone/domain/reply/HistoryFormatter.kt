package com.baiyu.phone.domain.reply

import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageType

/**
 * 把数据库里的消息整理成发给AI的聊天记录。写法照网页版：每条前面带时间戳，
 * 引用回复写成“(回复 某人 的消息: "原文"): 内容”。同一方连着说的多条会合并成一条。
 */
object HistoryFormatter {

    fun format(rows: List<MessageEntity>): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        for (m in rows) {
            val (role, text) = one(m) ?: continue
            if (text.isBlank()) continue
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
                ts + if (fromUser) "[你收到了一张用户描述的照片，内容是：'${m.content}']" else "[图片：${m.content}]"
                )
            MessageType.NARRATIVE -> m.role to (ts + "[旁白：${m.content}]")
            MessageType.RECALLED -> "user" to recalledNotice(m)
            MessageType.PAT -> "user" to "[系统提示：${m.content}]"
            else -> null
        }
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
