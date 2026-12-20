package com.baiyu.phone.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object MessageStatus {
    const val DONE = "done"
    const val PENDING = "pending"
    const val ERROR = "error"
}

/**
 * type：消息种类，见 MessageType。
 * extra：种类自带的补充内容。撤回消息里存的是被撤回的原话。
 * sender：群聊里这条消息是哪个成员说的（角色编号），单聊和用户自己发的为空。
 */
@Entity(tableName = "message", indices = [Index("characterId", "createdAt")])
data class MessageEntity(
    @PrimaryKey val id: String,
    val characterId: String,
    val role: String,
    val content: String,
    val status: String,
    val createdAt: Long,
    val type: String = MessageType.TEXT,
    val extra: String = "",
    val sender: String = ""
)
