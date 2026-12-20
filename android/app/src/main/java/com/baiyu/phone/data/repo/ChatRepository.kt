package com.baiyu.phone.data.repo

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.room.withTransaction
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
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

    suspend fun addUserMessage(cid: String, text: String) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            messageDao.save(MessageEntity(newId(), cid, "user", text, MessageStatus.DONE, now))
            characterDao.touch(cid, text.take(60), now)
        }
    }

    suspend fun dropInterrupted() = messageDao.dropPending()
}
