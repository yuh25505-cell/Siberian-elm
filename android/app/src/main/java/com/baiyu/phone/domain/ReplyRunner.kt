package com.baiyu.phone.domain

import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** 一次完整的“让AI回复”：按角色拼提示词和历史、调用接口、把整段回复写进数据库。 */
class ReplyRunner(private val db: AppDatabase, private val client: ChatClient) {

    /** 返回最终文字；角色不存在时返回 null。被中途停止会抛出取消。 */
    suspend fun run(cid: String, cfg: ApiConfig): String? {
        val character = db.characterDao().get(cid) ?: return null
        val bookIds = character.linkedWorldBookIds.split(',').filter { it.isNotBlank() }
        val books = if (bookIds.isEmpty()) emptyList() else db.worldBookDao().getByIds(bookIds)
        val history = db.messageDao().recentDone(cid, character.maxMemory.coerceAtLeast(1))
            .reversed()
            .map { it.role to it.content }
        val system = PromptBuilder.system(character, books)

        val id = newId()
        db.messageDao().save(
            MessageEntity(id, cid, "assistant", "", MessageStatus.PENDING, System.currentTimeMillis())
        )

        try {
            val text = client.complete(cfg, system, history)
            db.messageDao().update(id, text, MessageStatus.DONE)
            touch(cid, text)
            return text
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

    private suspend fun touch(cid: String, text: String) {
        db.characterDao().touch(cid, text.take(60), System.currentTimeMillis())
    }
}
