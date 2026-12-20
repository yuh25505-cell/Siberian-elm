package com.baiyu.phone.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversation")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val lastPreview: String,
    val updatedAt: Long,
    val systemPrompt: String
)
