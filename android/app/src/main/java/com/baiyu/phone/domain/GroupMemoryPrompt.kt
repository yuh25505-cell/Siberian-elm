package com.baiyu.phone.domain

import com.baiyu.phone.data.entity.WorldBookEntity

/** 群聊提示词里的记忆总结和世界书，写法照网页版。 */
object GroupMemoryPrompt {
    fun block(books: List<WorldBookEntity>, summaries: List<String>): String = buildString {
        if (summaries.isNotEmpty()) {
            append("\n\n# 对话记忆总结 (这是你和用户的长期记忆，必须严格遵守)\n")
            summaries.forEachIndexed { i, s -> append("- 总结${i + 1}: ").append(s.trim()).append("\n") }
        }
        val filled = books.filter { it.content.isNotBlank() }
        if (filled.isNotEmpty()) {
            append("\n\n# 核心世界观设定 (必须严格遵守以下所有设定)")
            filled.forEach { append("\n\n## 世界书: ").append(it.name).append("\n").append(it.content.trim()) }
            append("\n")
        }
    }
}
