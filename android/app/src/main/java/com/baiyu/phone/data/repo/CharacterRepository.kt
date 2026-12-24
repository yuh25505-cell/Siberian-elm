package com.baiyu.phone.data.repo

import androidx.room.withTransaction
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.files.AvatarStore
import com.baiyu.phone.domain.group.NpcMembers
import kotlinx.coroutines.flow.Flow

class CharacterRepository(private val db: AppDatabase, private val avatars: AvatarStore) {

    private val dao get() = db.characterDao()

    fun all(): Flow<List<CharacterEntity>> = dao.all()

    fun everyone(): Flow<List<CharacterEntity>> = dao.everyone()

    fun observe(id: String): Flow<CharacterEntity?> = dao.observe(id)

    suspend fun get(id: String): CharacterEntity? = dao.get(id)

    suspend fun save(c: CharacterEntity) = dao.save(c)

    suspend fun setPinned(id: String, pinned: Boolean) = dao.pin(id, pinned)

    suspend fun markRead(id: String) = dao.clearUnread(id)

    suspend fun delete(id: String) {
        val old = dao.get(id)
        // 删群时，这个群里的 NPC 成员记录一起清掉
        val npcs = if (old?.isGroup == true) {
            old.members.split(',').mapNotNull { dao.get(it) }.filter { NpcMembers.isMember(it) }
        } else {
            emptyList()
        }
        db.withTransaction {
            db.messageDao().deleteIn(id)
            dao.delete(id)
            npcs.forEach { dao.delete(it.id) }
        }
        avatars.delete(old?.avatarPath.orEmpty())
        avatars.delete(old?.charCallImage.orEmpty())
        avatars.delete(old?.userCallImage.orEmpty())
        npcs.forEach { avatars.delete(it.avatarPath) }
    }
}
