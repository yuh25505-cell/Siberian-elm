package com.baiyu.phone.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 一个角色 = 聊天列表里的一行。聊天记录不放这里，每条消息单独一行。 */
@Entity(tableName = "characters")
data class CharacterEntity(
    @PrimaryKey val id: String,
    val name: String,
    val avatarPath: String = "",
    val aiPersona: String = "",
    val myName: String = "",
    val myPersona: String = "",
    val maxMemory: Int = 20,
    val linkedWorldBookIds: String = "",
    val isPinned: Boolean = false,
    val unreadCount: Int = 0,
    val lastPreview: String = "",
    val updatedAt: Long,
    val createdAt: Long
)
