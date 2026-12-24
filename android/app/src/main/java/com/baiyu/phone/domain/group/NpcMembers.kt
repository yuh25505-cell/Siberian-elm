package com.baiyu.phone.domain.group

import com.baiyu.phone.common.newId
import com.baiyu.phone.data.dao.CharacterDao
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.files.AvatarStore
import com.baiyu.phone.domain.NpcCodec
import org.json.JSONObject
import java.io.File

/**
 * 进群的 NPC：拉进群那一刻照网页版复制一份名字、设定、头像，存成一条“不在任何列表里显示”的成员记录。
 * groupMeta 写成 {"npcMember":"原NPC编号"}，跟角色表一起进备份。
 */
object NpcMembers {
    private const val PICK = "npc:"
    private const val KEY = "npcMember"
    private const val TAG = "（NPC）"

    fun isMember(c: CharacterEntity): Boolean = c.groupMeta.startsWith("{\"$KEY\":")

    private fun source(c: CharacterEntity): String =
        runCatching { JSONObject(c.groupMeta).getString(KEY) }.getOrDefault("")

    /** 可以拉进群的 NPC（所有角色的 NPC 库，去重）；taken 是已经在群里的成员。 */
    fun options(all: List<CharacterEntity>, taken: List<CharacterEntity>): List<CharacterEntity> {
        val used = taken.filter { isMember(it) }.map { source(it) }.toSet()
        return all.filter { !it.isGroup && !isMember(it) }
            .flatMap { NpcCodec.decode(it.groupMeta) }
            .distinctBy { it.id }
            .filter { it.id !in used }
            .map {
                CharacterEntity(
                    id = PICK + it.id,
                    name = it.name + TAG,
                    avatarPath = it.avatar,
                    aiPersona = it.persona,
                    updatedAt = 0,
                    createdAt = 0
                )
            }
    }

    /** 选中的是 NPC 就存一条成员记录；是普通角色原样返回。 */
    suspend fun join(option: CharacterEntity, dao: CharacterDao, avatars: AvatarStore): CharacterEntity {
        if (!option.id.startsWith(PICK)) return option
        val file = File(option.avatarPath)
        val avatar = if (option.avatarPath.isNotBlank() && file.isFile) avatars.saveFile(file) else ""
        val now = System.currentTimeMillis()
        val row = option.copy(
            id = newId(),
            name = option.name.removeSuffix(TAG),
            avatarPath = avatar,
            groupMeta = JSONObject().put(KEY, option.id.removePrefix(PICK)).toString(),
            updatedAt = now,
            createdAt = now
        )
        dao.save(row)
        return row
    }
}
