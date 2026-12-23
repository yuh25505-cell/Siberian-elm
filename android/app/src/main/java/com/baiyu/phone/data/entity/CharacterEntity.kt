package com.baiyu.phone.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

const val DEFAULT_SUMMARY_PROMPT =
    "请你以第三人称的视角，客观、冷静、不带任何感情色彩地总结以下对话的核心事件和信息。禁止进行任何角色扮演或添加主观评论。"

/**
 * 一个角色 = 聊天列表里的一行。聊天记录不放这里，每条消息单独一行。
 * summaryLastAt：上次总结覆盖到的最后一条消息的时间；summaryDue：手动模式下已到条数、等用户去总结。
 * isGroup：是不是群聊；members：群聊里的成员（角色编号，逗号隔开），单聊时为空。
 * groupAnnouncement：群公告。groupMeta：群里的管理信息（群主、管理员、禁言、头衔、群昵称），见 GroupMeta。
 * visualCall：通话用“可视化界面”（对方画面和我的画面是两张图）；charCallImage、userCallImage：这两张图的路径。
 * replyMin、replyMax：AI一次回复的消息条数区间。
 */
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
    val createdAt: Long,
    val offlineEnabled: Boolean = false,
    val offlinePrompt: String = "",
    val offlineStyle: String = "",
    val offlineWordCount: Int = 300,
    val summaryEnabled: Boolean = false,
    val summaryAuto: Boolean = true,
    val summaryCount: Int = 20,
    val summaryPrompt: String = DEFAULT_SUMMARY_PROMPT,
    val summaryLastAt: Long = 0,
    val summaryDue: Boolean = false,
    val isGroup: Boolean = false,
    val members: String = "",
    val groupAnnouncement: String = "",
    val groupMeta: String = "",
    val visualCall: Boolean = false,
    val charCallImage: String = "",
    val userCallImage: String = "",
    val replyMin: Int = 2,
    val replyMax: Int = 5
)
