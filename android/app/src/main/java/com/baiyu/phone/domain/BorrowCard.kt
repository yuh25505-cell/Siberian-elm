package com.baiyu.phone.domain

import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import org.json.JSONObject

/** 编辑消息时写成“向你借钱X元，用于Y”，在这条后面补一张借条卡片（和网页版一样）。 */
object BorrowCard {
    private val FORMAT = Regex("向你借钱(\\d+(\\.\\d+)?)元，用于(.+)")

    suspend fun afterEdit(db: AppDatabase, cid: String, id: String, text: String) {
        val match = FORMAT.find(text.trim()) ?: return
        val amount = match.groupValues[1].toDoubleOrNull() ?: return
        val reason = match.groupValues[3].trim()
        val source = db.messageDao().recentAll(cid, Int.MAX_VALUE).firstOrNull { it.id == id } ?: return
        if (source.type != MessageType.TEXT) return
        val card = JSONObject()
            .put("head", "向 你 借钱")
            .put("content", "借款金额\n¥${"%.2f".format(amount)}\n\n借款用途：\n$reason")
            .put("foot", "借条")
        db.messageDao().save(
            source.copy(
                id = newId(),
                content = "[借条]",
                status = MessageStatus.DONE,
                createdAt = source.createdAt + 1,
                type = MessageType.KK_ITEM,
                extra = card.toString()
            )
        )
    }
}
