package com.baiyu.phone.ui.chat

import androidx.room.withTransaction
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.domain.reply.TransferCodec
import kotlinx.coroutines.flow.first
import org.json.JSONObject

/** 编辑后的一段内容。type 为空表示普通文字。 */
private data class Piece(val type: String?, val content: String, val extra: String = "")

private val STICKER_NAME = Regex("^\\[sticker:(.+?)]$", RegexOption.IGNORE_CASE)
private val BORROW = Regex("向你借钱(\\d+(\\.\\d+)?)元，用于(.+)")
private val PICTURE_URL = Regex(
    "^(https?://.*?\\.(png|jpg|jpeg|gif|webp|svg|bmp|ico|tiff))|^(https?://.*(catbox|postimg|imgbb|sinaimg|telegraph|wx[1-4])\\..*)",
    RegexOption.IGNORE_CASE
)

/** 和网页版一样：按写法认出表情包、借条、{"type":...} 格式、图片链接。 */
private suspend fun parse(app: BaiyuApp, cid: String, text: String): List<Piece> {
    STICKER_NAME.find(text)?.let { match ->
        val name = match.groupValues[1]
        val dao = app.db.stickerDao()
        val found = (dao.user().first() + dao.usableByAi(cid)).firstOrNull { it.name == name }
        if (found != null) return listOf(Piece(MessageType.STICKER, found.name, found.source))
    }
    BORROW.find(text)?.let { match ->
        val amount = match.groupValues[1].toDouble()
        val card = JSONObject()
            .put("head", "向 你 借钱")
            .put("content", "借款金额\n¥${"%.2f".format(amount)}\n\n借款用途：\n${match.groupValues[3].trim()}")
            .put("foot", "借条")
        return listOf(Piece(null, text), Piece(MessageType.KK_ITEM, text, card.toString()))
    }
    if (text.startsWith("{") && text.endsWith("}")) {
        val json = runCatching { JSONObject(text) }.getOrNull()
        val type = json?.optString("type")
        if (json != null && type == "transfer") {
            val amount = Math.round(json.optDouble("amount", 0.0) * 100) / 100.0
            if (amount >= 0.01) {
                return listOf(
                    Piece(MessageType.TRANSFER, json.optString("note").trim(), TransferCodec.encode(amount))
                )
            }
        }
        if (json != null && type == "share_link") {
            val title = json.optString("title").trim()
            if (title.isNotEmpty()) {
                val link = ShareLink(
                    title,
                    json.optString("description").trim(),
                    json.optString("source_name").trim(),
                    json.optString("content").trim()
                )
                return listOf(Piece(MessageType.TEXT, ShareLinkCodec.forAi(link), ShareLinkCodec.encode(link)))
            }
        }
        val body = json?.optString("content")?.ifBlank { json.optString("description") }.orEmpty()
        if (body.isNotBlank()) {
            when (type) {
                "text" -> return listOf(Piece(MessageType.TEXT, body))
                MessageType.VOICE, MessageType.IMAGE -> return listOf(Piece(type, body))
                MessageType.STICKER -> return listOf(
                    Piece(type, json?.optString("meaning").orEmpty().ifBlank { "表情" }, body)
                )
            }
        }
    }
    if (PICTURE_URL.containsMatchIn(text)) return listOf(Piece(MessageType.STICKER, "表情", text))
    return listOf(Piece(null, text))
}

/**
 * 保存编辑与拆分：第一段改在原消息上（认不出特殊写法时类型不变），
 * 后面的段落变成紧跟着的新消息，原消息之后的聊天整体往后挪。
 */
internal suspend fun saveEdited(app: BaiyuApp, m: MessageEntity, texts: List<String>) {
    val cid = m.characterId
    val pieces = texts.flatMap { parse(app, cid, it) }
    val first = pieces.firstOrNull() ?: return
    val rest = pieces.drop(1)
    val dao = app.db.messageDao()
    // 链接卡片、转账卡片改成普通文字时，要把卡片去掉
    val wasCard = ShareLinkCodec.decode(m.extra) != null || m.type == MessageType.TRANSFER
    app.db.withTransaction {
        if (rest.isNotEmpty()) {
            dao.sinceDone(cid, m.createdAt).forEach {
                dao.save(it.copy(createdAt = it.createdAt + rest.size))
            }
        }
        val type = first.type
        if (type == MessageType.TRANSFER && m.type == MessageType.TRANSFER) {
            // 只改金额和备注，已收款、已拒收的状态保留
            val amount = TransferCodec.decode(first.extra)?.amount
            val extra = runCatching { JSONObject(m.extra).put("amount", amount).toString() }.getOrDefault(first.extra)
            dao.finish(m.id, type, first.content, extra, m.status)
        } else if (wasCard && first.extra.isEmpty()) {
            dao.finish(m.id, type ?: MessageType.TEXT, first.content, "", m.status)
        } else if (type != null && !(type == m.type && first.extra.isEmpty())) {
            dao.finish(m.id, type, first.content, first.extra, m.status)
        }
        rest.forEachIndexed { i, p ->
            dao.save(
                MessageEntity(
                    newId(), cid, m.role, p.content, m.status, m.createdAt + i + 1,
                    p.type ?: MessageType.TEXT, p.extra, m.sender
                )
            )
        }
    }
    // 写入第一段文字，同时刷新聊天列表的预览
    app.repository.edit(cid, m.id, first.content)
}
