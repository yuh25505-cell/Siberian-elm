package com.baiyu.phone.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.baiyu.phone.data.entity.StickerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StickerDao {
    @Query("SELECT * FROM stickers WHERE kind = 'user' ORDER BY createdAt ASC")
    fun user(): Flow<List<StickerEntity>>

    @Query("SELECT * FROM stickers WHERE kind = 'common' ORDER BY createdAt ASC")
    fun common(): Flow<List<StickerEntity>>

    @Query("SELECT * FROM stickers WHERE kind = 'exclusive' AND ownerCid = :cid ORDER BY createdAt ASC")
    fun exclusive(cid: String): Flow<List<StickerEntity>>

    /** 这个角色能用的全部表情：通用的 + 它自己专属的。 */
    @Query("SELECT * FROM stickers WHERE kind = 'common' OR (kind = 'exclusive' AND ownerCid = :cid) ORDER BY kind DESC, createdAt ASC")
    suspend fun usableByAi(cid: String): List<StickerEntity>

    @Query("SELECT * FROM stickers WHERE kind = 'exclusive'")
    suspend fun allExclusive(): List<StickerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAll(list: List<StickerEntity>)

    @Query("SELECT * FROM stickers WHERE id IN (:ids)")
    suspend fun getMany(ids: List<String>): List<StickerEntity>

    @Query("DELETE FROM stickers WHERE id IN (:ids)")
    suspend fun deleteMany(ids: List<String>)

    @Query("UPDATE stickers SET name = :name WHERE id = :id")
    suspend fun rename(id: String, name: String)

    @Query("UPDATE stickers SET categoryId = :categoryId WHERE id IN (:ids)")
    suspend fun moveMany(ids: List<String>, categoryId: String)

    @Query("UPDATE stickers SET categoryId = '' WHERE categoryId = :categoryId")
    suspend fun clearCategory(categoryId: String)

    @Query("SELECT id FROM stickers WHERE categoryId = :categoryId")
    suspend fun idsInCategory(categoryId: String): List<String>

    /** 备份用：整张表读出来。 */
    @Query("SELECT * FROM stickers")
    suspend fun list(): List<StickerEntity>

    /** 导入备份覆盖时：整张表清空。 */
    @Query("DELETE FROM stickers")
    suspend fun clear()
}
