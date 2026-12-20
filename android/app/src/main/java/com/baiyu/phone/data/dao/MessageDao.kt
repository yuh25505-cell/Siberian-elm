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
    @Query(
        "SELECT * FROM message WHERE characterId = :cid AND type != 'inner_voice' " +
            "ORDER BY createdAt DESC, id DESC"
    )
    fun pagingSource(cid: String): PagingSource<Int, MessageEntity>

    @Query(
        "SELECT * FROM message WHERE characterId = :cid AND status = 'done' AND type != 'inner_voice' " +
            "ORDER BY createdAt DESC, id DESC LIMIT :limit"
    )
    suspend fun recentDone(cid: String, limit: Int): List<MessageEntity>

    /** 最新的若干条（含心声和出错的，不含正在等待的），用来找“AI最后一轮回复”。 */
    @Query(
        "SELECT * FROM message WHERE characterId = :cid AND status != 'pending' " +
            "ORDER BY createdAt DESC, id DESC LIMIT :limit"
    )
    suspend fun recentAll(cid: String, limit: Int): List<MessageEntity>

    @Query(
        "SELECT content FROM message WHERE characterId = :cid AND type = 'inner_voice' " +
            "ORDER BY createdAt DESC, id DESC LIMIT 1"
    )
    fun latestInnerVoice(cid: String): Flow<String?>

    @Query("SELECT EXISTS(SELECT 1 FROM message WHERE characterId = :cid AND status = 'pending')")
    fun busy(cid: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(m: MessageEntity)

    @Query("UPDATE message SET content = :content, status = :status WHERE id = :id")
    suspend fun update(id: String, content: String, status: String)

    @Query("UPDATE message SET content = :content WHERE id = :id")
    suspend fun setContent(id: String, content: String)

    @Query(
        "UPDATE message SET type = :type, content = :content, extra = :extra, status = :status " +
            "WHERE id = :id"
    )
    suspend fun finish(id: String, type: String, content: String, extra: String, status: String)

    @Query("DELETE FROM message WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM message WHERE id IN (:ids)")
    suspend fun deleteMany(ids: List<String>)

    @Query("DELETE FROM message WHERE characterId = :cid")
    suspend fun deleteIn(cid: String)

    @Query("DELETE FROM message WHERE status = 'pending'")
    suspend fun dropPending()
}
