package com.baiyu.phone.domain.reply

import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageType

/** 把数据库里的消息整理成发给AI的聊天记录。同一方连着说的多条会合并成一条。 */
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

    private fun one(m: MessageEntity): Pair<String, String>? = when (m.type) {
        MessageType.TEXT -> m.role to m.content
        MessageType.VOICE -> m.role to "[语音消息：${m.content}]"
        MessageType.STICKER -> m.role to "[表情包：${m.content}]"
        MessageType.IMAGE -> m.role to "[图片：${m.content}]"
        MessageType.NARRATIVE -> m.role to "[旁白：${m.content}]"
        MessageType.RECALLED -> "user" to "[系统提示：你刚刚说了一句“${m.extra}”，但立刻就撤回了它。]"
        MessageType.PAT -> "user" to "[系统提示：${m.content}]"
        else -> null
    }
}
