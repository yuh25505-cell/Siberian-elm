package com.baiyu.phone.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "world_book_categories")
data class WorldBookCategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long
)
