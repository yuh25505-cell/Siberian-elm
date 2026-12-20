package com.baiyu.phone.data.repo

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.room.withTransaction
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.ConversationEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import kotlinx.coroutines.flow.Flow

/** 对话和消息的存取，界面只通过它读写，不直接碰数据库。 */
class ChatRepository(private val db: AppDatabase) {

    private val conversationDao get() = db.conversationDao()
    private val messageDao get() = db.messageDao()

    fun conversations(): Flow<List<ConversationEntity>> = conversationDao.all()

    fun conversation(id: String): Flow<ConversationEntity?> = conversationDao.observe(id)

    fun messages(cid: String): Flow<PagingData<MessageEntity>> =
        Pager(PagingConfig(pageSize = 40, initialLoadSize = 60, enablePlaceholders = false)) {
            messageDao.pagingSource(cid)
        }.flow

    fun isBusy(cid: String): Flow<Boolean> = messageDao.busy(cid)

    suspend fun createConversation(title: String): String {
        val id = newId()
        conversationDao.save(ConversationEntity(id, title, "", System.currentTimeMillis(), ""))
        return id
    }

    suspend fun rename(id: String, title: String) = conversationDao.rename(id, title)

    suspend fun delete(id: String) {
        db.withTransaction {
            messageDao.deleteIn(id)
            conversationDao.delete(id)
        }
    }

    suspend fun addUserMessage(cid: String, text: String) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            messageDao.save(MessageEntity(newId(), cid, "user", text, MessageStatus.DONE, now))
            conversationDao.touch(cid, text.take(60), now)
        }
    }

    suspend fun markInterruptedAsFailed() = messageDao.failStreaming()
}
