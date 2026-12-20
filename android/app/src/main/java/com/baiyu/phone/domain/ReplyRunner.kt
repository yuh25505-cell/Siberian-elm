package com.baiyu.phone.domain

import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.domain.reply.Bubble
import com.baiyu.phone.domain.reply.HistoryFormatter
import com.baiyu.phone.domain.reply.ParsedReply
import com.baiyu.phone.domain.reply.ReplyParser
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** 一次完整的“让AI回复”：拼提示词和历史、调用接口、把整段回复拆成多条气泡写进数据库。 */
class ReplyRunner(private val db: AppDatabase, private val client: ChatClient) {

    /** 返回最后一条气泡的预览文字（用于列表和通知）；角色不存在时返回 null。被中途停止会抛出取消。 */
    suspend fun run(cid: String, cfg: ApiConfig): String? {
        val character = db.characterDao().get(cid) ?: return null
        val bookIds = character.linkedWorldBookIds.split(',').filter { it.isNotBlank() }
        val books = if (bookIds.isEmpty()) emptyList() else db.worldBookDao().getByIds(bookIds)
        val rows = db.messageDao().recentDone(cid, character.maxMemory.coerceAtLeast(1)).reversed()
        val history = HistoryFormatter.format(rows)
        val system = PromptBuilder.system(character, books)

        val id = newId()
        val t0 = System.currentTimeMillis()
        db.messageDao().save(MessageEntity(id, cid, "assistant", "", MessageStatus.PENDING, t0))

        try {
            val raw = client.complete(cfg, system, history)
            val preview = write(cid, id, t0, ReplyParser.parse(raw, character.name))
            touch(cid, preview)
            return preview
        } catch (e: CancellationException) {
            withContext(NonCancellable) { db.messageDao().delete(id) }
            throw e
        } catch (e: Exception) {
            val shown = "回复失败：${e.message ?: "网络出错"}"
            db.messageDao().update(id, shown, MessageStatus.ERROR)
            touch(cid, shown)
            return shown
        }
    }

    /** 第一条气泡落在占位那一行，其余的依次往后排。 */
    private suspend fun write(cid: String, pendingId: String, t0: Long, parsed: ParsedReply): String {
        val dao = db.messageDao()
        val bubbles = parsed.bubbles
        val preview: String
        if (bubbles.isEmpty()) {
            preview = "回复失败：AI没有返回可显示的内容"
            dao.finish(pendingId, MessageType.TEXT, preview, "", MessageStatus.ERROR)
        } else {
            bubbles.forEachIndexed { i, b ->
                if (i == 0) {
                    dao.finish(pendingId, b.type, b.content, b.extra, MessageStatus.DONE)
                } else {
                    dao.save(
                        MessageEntity(
                            newId(), cid, "assistant", b.content, MessageStatus.DONE,
                            t0 + i, b.type, b.extra
                        )
                    )
                }
            }
            preview = previewOf(bubbles.last())
        }
        parsed.innerVoice?.let {
            dao.save(
                MessageEntity(
                    newId(), cid, "assistant", it, MessageStatus.DONE,
                    t0 + bubbles.size + 1, MessageType.INNER_VOICE
                )
            )
        }
        return preview
    }

    private fun previewOf(b: Bubble): String = when (b.type) {
        MessageType.VOICE -> "[语音]"
        MessageType.STICKER -> "[表情]"
        MessageType.IMAGE -> "[图片]"
        MessageType.RECALLED -> "撤回了一条消息"
        else -> b.content
    }

    private suspend fun touch(cid: String, text: String) {
        db.characterDao().touch(cid, text.take(60), System.currentTimeMillis())
    }
}
