package com.baiyu.phone.data.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.baiyu.phone.data.entity.MessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Query("SELECT * FROM message WHERE conversationId = :cid ORDER BY createdAt DESC, id DESC")
    fun pagingSource(cid: String): PagingSource<Int, MessageEntity>

    @Query(
        "SELECT * FROM message WHERE conversationId = :cid AND status = 'done' " +
            "ORDER BY createdAt DESC, id DESC LIMIT :limit"
    )
    suspend fun recentDone(cid: String, limit: Int): List<MessageEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM message WHERE conversationId = :cid AND status = 'streaming')")
    fun busy(cid: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(m: MessageEntity)

    @Query("UPDATE message SET content = :content, status = :status WHERE id = :id")
    suspend fun update(id: String, content: String, status: String)

    @Query("DELETE FROM message WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM message WHERE conversationId = :cid")
    suspend fun deleteIn(cid: String)

    @Query("UPDATE message SET status = 'error' WHERE status = 'streaming'")
    suspend fun failStreaming()
}
