package com.baiyu.phone.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 用户表情的分类。 */
@Entity(tableName = "sticker_categories")
data class StickerCategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long
)
