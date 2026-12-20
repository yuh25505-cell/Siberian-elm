package com.baiyu.phone.data.repo

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.room.withTransaction
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.domain.reply.BubblePreview
import kotlinx.coroutines.flow.Flow

/** 聊天消息的存取，界面只通过它读写，不直接碰数据库。 */
class ChatRepository(private val db: AppDatabase) {

    private val characterDao get() = db.characterDao()
    private val messageDao get() = db.messageDao()

    fun messages(cid: String): Flow<PagingData<MessageEntity>> =
        Pager(PagingConfig(pageSize = 40, initialLoadSize = 60, enablePlaceholders = false)) {
            messageDao.pagingSource(cid)
        }.flow

    fun isBusy(cid: String): Flow<Boolean> = messageDao.busy(cid)

    fun innerVoices(cid: String): Flow<List<MessageEntity>> = messageDao.innerVoices(cid)

    suspend fun clearInnerVoices(cid: String) = messageDao.clearInnerVoices(cid)

    /** quote：引用回复时被引用消息的编码（空表示没有引用）。 */
    suspend fun addUserMessage(cid: String, text: String, quote: String = "") {
        val now = System.currentTimeMillis()
        db.withTransaction {
            messageDao.save(
                MessageEntity(newId(), cid, "user", text, MessageStatus.DONE, now, MessageType.TEXT, quote)
            )
            characterDao.touch(cid, text.take(60), now)
        }
    }

    /** 用户发表情/照片/语音：表情的 extra 存图片来源，照片和语音的 content 是文字内容。 */
    suspend fun addUserItem(cid: String, type: String, content: String, extra: String = "") {
        val now = System.currentTimeMillis()
        db.withTransaction {
            messageDao.save(
                MessageEntity(newId(), cid, "user", content, MessageStatus.DONE, now, type, extra)
            )
            characterDao.touch(cid, BubblePreview.of(type, content).take(60), now)
        }
    }

    suspend fun edit(cid: String, id: String, text: String) {
        messageDao.setContent(id, text)
        refreshPreview(cid)
    }

    suspend fun delete(cid: String, ids: Collection<String>) {
        ids.chunked(500).forEach { messageDao.deleteMany(it) }
        refreshPreview(cid)
    }

    /** 撤回：发出 2 分钟内可以撤回，超时返回 false。原话留在补充内容里，AI只会知道“用户撤回了一条消息”。 */
    suspend fun recall(cid: String, m: MessageEntity): Boolean {
        if (System.currentTimeMillis() - m.createdAt > RECALL_LIMIT_MS) return false
        messageDao.finish(m.id, MessageType.RECALLED, "你撤回了一条消息", m.content, MessageStatus.DONE)
        refreshPreview(cid)
        return true
    }

    /** 重新生成：把AI最后连着的那一轮回复（含心声、出错的）删掉。最后一条不是AI发的就返回 false。 */
    suspend fun removeLastAiTurn(cid: String): Boolean {
        val ids = messageDao.recentAll(cid, 200).takeWhile { it.role == "assistant" }.map { it.id }
        if (ids.isEmpty()) return false
        delete(cid, ids)
        return true
    }

    suspend fun dropInterrupted() = messageDao.dropPending()

    private suspend fun refreshPreview(cid: String) {
        val last = messageDao.recentAll(cid, 10).firstOrNull { it.type != MessageType.INNER_VOICE }
        if (last == null) {
            characterDao.touch(cid, "", System.currentTimeMillis())
        } else {
            characterDao.touch(cid, BubblePreview.of(last.type, last.content).take(60), last.createdAt)
        }
    }

    private companion object {
        const val RECALL_LIMIT_MS = 2 * 60 * 1000L
    }
}
