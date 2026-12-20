package com.baiyu.phone.domain

import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.WorldBookEntity

/** 把角色设定、我的设定、绑定的世界书拼成给AI的“系统提示词”。 */
object PromptBuilder {

    fun system(c: CharacterEntity, books: List<WorldBookEntity>): String = buildString {
        append("你正在和用户聊天，请完全以「${c.name}」的身份回复。")
        if (c.aiPersona.isNotBlank()) {
            append("\n\n【角色设定】\n").append(c.aiPersona.trim())
        }
        if (c.myName.isNotBlank() || c.myPersona.isNotBlank()) {
            append("\n\n【用户设定】")
            if (c.myName.isNotBlank()) append("\n用户的名字：").append(c.myName.trim())
            if (c.myPersona.isNotBlank()) append("\n").append(c.myPersona.trim())
        }
        if (books.isNotEmpty()) {
            append("\n\n【世界书】")
            books.forEach { append("\n\n《").append(it.name).append("》\n").append(it.content.trim()) }
        }
    }
}
