package com.baiyu.phone.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.baiyu.phone.data.entity.StickerCategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StickerCategoryDao {
    @Query("SELECT * FROM sticker_categories ORDER BY createdAt ASC")
    fun all(): Flow<List<StickerCategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(c: StickerCategoryEntity)

    @Query("UPDATE sticker_categories SET name = :name WHERE id = :id")
    suspend fun rename(id: String, name: String)

    @Query("DELETE FROM sticker_categories WHERE id = :id")
    suspend fun delete(id: String)
}
