package com.baiyu.phone.domain

import android.os.SystemClock
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** 一次完整的“让AI回复”：拼历史、调用接口、把边生成的文字写进数据库。 */
class ReplyRunner(private val db: AppDatabase, private val client: ChatClient) {

    /** 返回最终文字；对话不存在时返回 null。被中途停止会抛出取消。 */
    suspend fun run(cid: String, cfg: ApiConfig): String? {
        val conversation = db.conversationDao().get(cid) ?: return null
        val history = db.messageDao().recentDone(cid, HISTORY_LIMIT)
            .reversed()
            .map { it.role to it.content }
        val prompt = buildList {
            if (conversation.systemPrompt.isNotBlank()) add("system" to conversation.systemPrompt)
            addAll(history)
        }

        val id = newId()
        db.messageDao().save(
            MessageEntity(id, cid, "assistant", "", MessageStatus.STREAMING, System.currentTimeMillis())
        )

        val text = StringBuilder()
        var lastWrite = 0L
        try {
            client.stream(cfg.baseUrl, cfg.apiKey, cfg.model, prompt).collect { piece ->
                text.append(piece)
                val now = SystemClock.elapsedRealtime()
                if (now - lastWrite >= WRITE_INTERVAL_MS) {
                    db.messageDao().update(id, text.toString(), MessageStatus.STREAMING)
                    lastWrite = now
                }
            }
            db.messageDao().update(id, text.toString(), MessageStatus.DONE)
            touch(cid, text.toString())
            return text.toString()
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                if (text.isEmpty()) {
                    db.messageDao().delete(id)
                } else {
                    db.messageDao().update(id, text.toString(), MessageStatus.DONE)
                    touch(cid, text.toString())
                }
            }
            throw e
        } catch (e: Exception) {
            val shown = if (text.isEmpty()) "回复失败：${e.message ?: "网络出错"}" else text.toString()
            db.messageDao().update(id, shown, MessageStatus.ERROR)
            touch(cid, shown)
            return shown
        }
    }

    private suspend fun touch(cid: String, text: String) {
        db.conversationDao().touch(cid, text.take(60), System.currentTimeMillis())
    }

    private companion object {
        const val HISTORY_LIMIT = 40
        const val WRITE_INTERVAL_MS = 150L
    }
}
