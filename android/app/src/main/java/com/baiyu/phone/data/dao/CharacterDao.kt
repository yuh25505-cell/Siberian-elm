package com.baiyu.phone.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.baiyu.phone.data.entity.CharacterEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CharacterDao {
    /** 列表用：不含进群的 NPC 成员记录。 */
    @Query("SELECT * FROM characters WHERE groupMeta NOT LIKE '{\"npcMember\":%' ORDER BY isPinned DESC, updatedAt DESC")
    fun all(): Flow<List<CharacterEntity>>

    /** 认群成员用：连进群的 NPC 一起。 */
    @Query("SELECT * FROM characters")
    fun everyone(): Flow<List<CharacterEntity>>

    @Query("SELECT * FROM characters WHERE id = :id")
    fun observe(id: String): Flow<CharacterEntity?>

    @Query("SELECT * FROM characters WHERE id = :id")
    suspend fun get(id: String): CharacterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(c: CharacterEntity)

    /** 编辑群成员：只改名字和人设。 */
    @Query("UPDATE characters SET name = :name, aiPersona = :persona WHERE id = :id")
    suspend fun editMember(id: String, name: String, persona: String)

    /** 只改群的管理信息。 */
    @Query("UPDATE characters SET groupMeta = :meta WHERE id = :id")
    suspend fun setGroupMeta(id: String, meta: String)

    @Query("UPDATE characters SET lastPreview = CASE WHEN :preview LIKE '[SEND_LOCATION]%' THEN '[位置]' ELSE :preview END, updatedAt = :at WHERE id = :id")
    suspend fun touch(id: String, preview: String, at: Long)

    @Query("UPDATE characters SET avatarPath = :path WHERE id = :id")
    suspend fun setAvatar(id: String, path: String)

    @Query("UPDATE characters SET isPinned = :pinned WHERE id = :id")
    suspend fun pin(id: String, pinned: Boolean)

    @Query("UPDATE characters SET unreadCount = unreadCount + 1 WHERE id = :id")
    suspend fun addUnread(id: String)

    @Query("UPDATE characters SET unreadCount = 0 WHERE id = :id")
    suspend fun clearUnread(id: String)

    @Query("UPDATE characters SET summaryDue = :due WHERE id = :id")
    suspend fun setSummaryDue(id: String, due: Boolean)

    @Query("UPDATE characters SET summaryLastAt = :at, summaryDue = :due WHERE id = :id")
    suspend fun setSummaryState(id: String, at: Long, due: Boolean)

    @Query("DELETE FROM characters WHERE id = :id")
    suspend fun delete(id: String)

    /** 功能里遍历角色用：不含进群的 NPC 成员记录。 */
    @Query("SELECT * FROM characters WHERE groupMeta NOT LIKE '{\"npcMember\":%'")
    suspend fun list(): List<CharacterEntity>

    /** 备份用：整张表读出来。 */
    @Query("SELECT * FROM characters")
    suspend fun listAll(): List<CharacterEntity>

    /** 导入备份覆盖时：整张表清空。 */
    @Query("DELETE FROM characters")
    suspend fun clear()
}
