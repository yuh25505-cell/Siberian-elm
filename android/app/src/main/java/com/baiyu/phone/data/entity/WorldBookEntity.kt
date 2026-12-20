package com.baiyu.phone.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 一本世界书。categoryId 为空字符串表示没有分类。 */
@Entity(tableName = "world_books")
data class WorldBookEntity(
    @PrimaryKey val id: String,
    val name: String,
    val content: String,
    val categoryId: String,
    val createdAt: Long
)
