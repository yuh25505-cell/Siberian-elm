package com.baiyu.phone.domain

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.card.CharacterCardParser
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.WorldBookCategoryEntity
import com.baiyu.phone.data.entity.WorldBookEntity
import com.baiyu.phone.data.files.AvatarStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 导入角色卡：读文件、解析、一次性写入角色、头像、开场白和卡里自带的世界书。 */
class CardImporter(
    private val ctx: Context,
    private val db: AppDatabase,
    private val avatars: AvatarStore
) {
    /** 成功返回新角色的编号，文件读不出来或不是角色卡返回 null。 */
    suspend fun import(uri: Uri): String? = withContext(Dispatchers.IO) {
        var bytes: ByteArray? = null
        try {
            bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (_: Exception) {
        }
        val data = bytes ?: return@withContext null
        val card = CharacterCardParser.parse(data) ?: return@withContext null

        val avatar = if (CharacterCardParser.isPng(data)) avatars.saveBytes(data) else ""
        val now = System.currentTimeMillis()
        val charId = newId()
        val categoryId = if (card.bookEntries.isEmpty()) "" else newId()
        val books = card.bookEntries.map { (title, content) ->
            WorldBookEntity(newId(), title, content, categoryId, now)
        }

        db.withTransaction {
            if (categoryId.isNotEmpty()) {
                db.worldBookCategoryDao().save(WorldBookCategoryEntity(categoryId, card.name, now))
            }
            books.forEach { db.worldBookDao().save(it) }
            db.characterDao().save(
                CharacterEntity(
                    id = charId,
                    name = card.name,
                    avatarPath = avatar,
                    aiPersona = card.persona,
                    linkedWorldBookIds = books.joinToString(",") { it.id },
                    lastPreview = card.firstMessage.take(60),
                    updatedAt = now,
                    createdAt = now
                )
            )
            if (card.firstMessage.isNotBlank()) {
                db.messageDao().save(
                    MessageEntity(newId(), charId, "assistant", card.firstMessage, MessageStatus.DONE, now)
                )
            }
        }
        charId
    }
}
