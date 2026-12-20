package com.baiyu.phone.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.baiyu.phone.data.entity.CallRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CallRecordDao {
    @Query("SELECT * FROM call_records ORDER BY startedAt DESC")
    fun all(): Flow<List<CallRecordEntity>>

    @Query("SELECT * FROM call_records WHERE id = :id")
    suspend fun get(id: String): CallRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(r: CallRecordEntity)

    @Query("UPDATE call_records SET customName = :name WHERE id = :id")
    suspend fun rename(id: String, name: String)

    @Query("DELETE FROM call_records WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM call_records")
    suspend fun list(): List<CallRecordEntity>

    @Query("DELETE FROM call_records")
    suspend fun clear()
}
