package com.baiyu.phone.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.baiyu.phone.data.entity.WorldBookCategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorldBookCategoryDao {
    @Query("SELECT * FROM world_book_categories ORDER BY createdAt ASC")
    fun all(): Flow<List<WorldBookCategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(c: WorldBookCategoryEntity)

    @Query("UPDATE world_book_categories SET name = :name WHERE id = :id")
    suspend fun rename(id: String, name: String)

    @Query("DELETE FROM world_book_categories WHERE id = :id")
    suspend fun delete(id: String)

    /** 备份用：整张表读出来。 */
    @Query("SELECT * FROM world_book_categories")
    suspend fun list(): List<WorldBookCategoryEntity>

    /** 导入备份覆盖时：整张表清空。 */
    @Query("DELETE FROM world_book_categories")
    suspend fun clear()
}
