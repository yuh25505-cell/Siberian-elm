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
        "SELECT * FROM message WHERE characterId = :cid AND type NOT IN ('inner_voice', 'summary', 'hidden_hint') " +
            "ORDER BY createdAt DESC, id DESC"
    )
    fun pagingSource(cid: String): PagingSource<Int, MessageEntity>

    @Query(
        "SELECT * FROM message WHERE characterId = :cid AND status = 'done' " +
            "AND type NOT IN ('inner_voice', 'summary') " +
            "ORDER BY createdAt DESC, id DESC LIMIT :limit"
    )
    suspend fun recentDone(cid: String, limit: Int): List<MessageEntity>

    /** 最新的若干条（含心声和出错的，不含正在等待的和总结），用来找“AI最后一轮回复”。 */
    @Query(
        "SELECT * FROM message WHERE characterId = :cid AND status != 'pending' AND type != 'summary' " +
            "ORDER BY createdAt DESC, id DESC LIMIT :limit"
    )
    suspend fun recentAll(cid: String, limit: Int): List<MessageEntity>

    @Query(
        "SELECT content FROM message WHERE characterId = :cid AND type = 'inner_voice' " +
            "ORDER BY createdAt DESC, id DESC LIMIT 1"
    )
    fun latestInnerVoice(cid: String): Flow<String?>

    /** 全部心声，新的在前。 */
    @Query(
        "SELECT * FROM message WHERE characterId = :cid AND type = 'inner_voice' " +
            "ORDER BY createdAt DESC, id DESC"
    )
    fun innerVoices(cid: String): Flow<List<MessageEntity>>

    @Query("DELETE FROM message WHERE characterId = :cid AND type = 'inner_voice'")
    suspend fun clearInnerVoices(cid: String)

    /** 全部总结，旧的在前。 */
    @Query(
        "SELECT * FROM message WHERE characterId = :cid AND type = 'summary' " +
            "ORDER BY createdAt ASC, id ASC"
    )
    fun summaries(cid: String): Flow<List<MessageEntity>>

    @Query(
        "SELECT * FROM message WHERE characterId = :cid AND type = 'summary' " +
            "ORDER BY createdAt ASC, id ASC"
    )
    suspend fun summaryList(cid: String): List<MessageEntity>

    /** 某个时间之后的聊天条数（不含心声和总结）。 */
    @Query(
        "SELECT COUNT(*) FROM message WHERE characterId = :cid AND status = 'done' " +
            "AND type NOT IN ('inner_voice', 'summary') AND createdAt > :since"
    )
    suspend fun countSince(cid: String, since: Long): Int

    /** 某个时间之后的聊天，旧的在前。 */
    @Query(
        "SELECT * FROM message WHERE characterId = :cid AND status = 'done' " +
            "AND type NOT IN ('inner_voice', 'summary') AND createdAt > :since " +
            "ORDER BY createdAt ASC, id ASC"
    )
    suspend fun sinceDone(cid: String, since: Long): List<MessageEntity>

    @Query(
        "SELECT MAX(createdAt) FROM message WHERE characterId = :cid AND status = 'done' " +
            "AND type NOT IN ('inner_voice', 'summary')"
    )
    suspend fun latestDoneAt(cid: String): Long?

    @Query("SELECT EXISTS(SELECT 1 FROM message WHERE characterId = :cid AND status = 'pending')")
    fun busy(cid: String): Flow<Boolean>

    /** 按时间戳找一条转账（AI回应转账时用时间戳指明是哪一条）。 */
    @Query(
        "SELECT * FROM message WHERE characterId = :cid AND type = 'transfer' AND createdAt = :ts LIMIT 1"
    )
    suspend fun transferAt(cid: String, ts: Long): MessageEntity?

    /** 按时间戳找一个群红包（AI抢红包时用时间戳指明是哪一个）。 */
    @Query(
        "SELECT * FROM message WHERE characterId = :cid AND type = 'red_packet' AND createdAt = :ts LIMIT 1"
    )
    suspend fun packetAt(cid: String, ts: Long): MessageEntity?

    /** 按时间戳找一个群投票（AI投票时用时间戳指明是哪一个）。 */
    @Query(
        "SELECT * FROM message WHERE characterId = :cid AND type = 'poll' AND createdAt = :ts LIMIT 1"
    )
    suspend fun pollAt(cid: String, ts: Long): MessageEntity?

    /** 最近一条还没处理的、用户发出的转账（AI没写对时间戳时兜底用）。 */
    @Query(
        "SELECT * FROM message WHERE characterId = :cid AND type = 'transfer' AND role = 'user' " +
            "AND extra LIKE '%\"status\":\"pending\"%' AND extra LIKE '%\"refund\":false%' " +
            "ORDER BY createdAt DESC LIMIT 1"
    )
    suspend fun latestPendingUserTransfer(cid: String): MessageEntity?

    /** 某一方最近一条还没回应的情侣空间邀请。 */
    @Query(
        "SELECT * FROM message WHERE characterId = :cid AND type = 'lovers_space_invitation' " +
            "AND extra = 'pending' AND role = :role ORDER BY createdAt DESC LIMIT 1"
    )
    suspend fun pendingInvite(cid: String, role: String): MessageEntity?

    /** 角色现在的状态（最近一次更新的）。 */
    @Query(
        "SELECT extra FROM message WHERE characterId = :cid AND type = 'status_update' " +
            "ORDER BY createdAt DESC LIMIT 1"
    )
    fun latestStatus(cid: String): Flow<String?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(m: MessageEntity)

    @Query("UPDATE message SET content = :content, status = :status WHERE id = :id")
    suspend fun update(id: String, content: String, status: String)

    @Query("UPDATE message SET content = :content WHERE id = :id")
    suspend fun setContent(id: String, content: String)

    @Query("UPDATE message SET extra = :extra WHERE id = :id")
    suspend fun setExtra(id: String, extra: String)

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

    /** 清空聊天：消息和心声都删，记忆总结保留。 */
    @Query("DELETE FROM message WHERE characterId = :cid AND type != 'summary'")
    suspend fun clearChat(cid: String)

    @Query("DELETE FROM message WHERE status = 'pending'")
    suspend fun dropPending()

    /** 备份用：按时间从旧到新分页读，不含还在等待的。 */
    @Query(
        "SELECT * FROM message WHERE status != 'pending' ORDER BY createdAt ASC, id ASC " +
            "LIMIT :limit OFFSET :offset"
    )
    suspend fun page(limit: Int, offset: Int): List<MessageEntity>

    /** 导入备份时批量写入。 */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAll(list: List<MessageEntity>)

    /** 导入备份覆盖时：整张表清空。 */
    @Query("DELETE FROM message")
    suspend fun clear()
}
