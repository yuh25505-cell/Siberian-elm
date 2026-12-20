package com.baiyu.phone.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object MessageStatus {
    const val DONE = "done"
    const val STREAMING = "streaming"
    const val ERROR = "error"
}

@Entity(tableName = "message", indices = [Index("conversationId", "createdAt")])
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val status: String,
    val createdAt: Long
)
