package com.baiyu.phone.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 表情包的三种归属。 */
object StickerKind {
    /** 用户自己发的表情（可分类）。 */
    const val USER = "user"

    /** AI通用表情：所有角色都能用。 */
    const val COMMON = "common"

    /** 角色专属表情：只有这个角色能用。 */
    const val EXCLUSIVE = "exclusive"
}

/**
 * 一个表情。source 是图片来源：本地图片存的是应用里的文件路径，网上的图存的是链接（以 http 开头）。
 * ownerCid 只有专属表情才有值；categoryId 只有用户表情才用，空表示“未分类”。
 */
@Entity(tableName = "stickers", indices = [Index("kind"), Index("ownerCid")])
data class StickerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val source: String,
    val kind: String,
    val ownerCid: String = "",
    val categoryId: String = "",
    val createdAt: Long
)
