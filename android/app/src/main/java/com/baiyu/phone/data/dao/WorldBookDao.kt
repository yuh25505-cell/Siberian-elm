package com.baiyu.phone.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.baiyu.phone.data.entity.WorldBookEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorldBookDao {
    @Query("SELECT * FROM world_books ORDER BY createdAt DESC")
    fun all(): Flow<List<WorldBookEntity>>

    @Query("SELECT * FROM world_books WHERE id = :id")
    suspend fun get(id: String): WorldBookEntity?

    @Query("SELECT * FROM world_books WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<WorldBookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(b: WorldBookEntity)

    @Query("UPDATE world_books SET categoryId = '' WHERE categoryId = :categoryId")
    suspend fun clearCategory(categoryId: String)

    @Query("DELETE FROM world_books WHERE id = :id")
    suspend fun delete(id: String)

    /** 备份用：整张表读出来。 */
    @Query("SELECT * FROM world_books")
    suspend fun list(): List<WorldBookEntity>

    /** 导入备份覆盖时：整张表清空。 */
    @Query("DELETE FROM world_books")
    suspend fun clear()
}
