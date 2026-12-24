package com.baiyu.phone.domain

import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.WorldBookEntity
import com.baiyu.phone.data.settings.ChatLookStore
import com.baiyu.phone.data.settings.VoiceStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 把角色设定、我的设定、世界书、记忆总结拼成给AI的“系统提示词”。
 * 写法照网页版单聊提示词来，只保留新版已经做了的功能；
 * 后面每迁一个功能，就把对应的指令补进来。线下模式单独一套（offline）。
 */
object PromptBuilder {

    fun system(
        c: CharacterEntity,
        books: List<WorldBookEntity>,
        now: Long = System.currentTimeMillis(),
        stickers: List<String> = emptyList(),
        summaries: List<String> = emptyList()
    ): String {
        val time = SimpleDateFormat("yyyy年M月d日 EEEE HH:mm", Locale.CHINA).format(Date(now))
        return buildString {
            append(part1(c, books, summaries))
            append(part2(c.replyMin, c.replyMax, ChatLookStore.voiceOf(c.id)))
            append(part3(time))
            append(part4(stickers))
        }
    }

    /** 线下模式：照网页版“线下约会”提示词。聊天记录照常放在对话里发给AI，不在这里重复一遍。 */
    fun offline(c: CharacterEntity, books: List<WorldBookEntity>, summaries: List<String>): String {
        val prompt = c.offlinePrompt.ifBlank {
            "你正在和用户进行一次私密的线下约会，场景可以是一个安静的咖啡馆、温馨的家中、或是浪漫的海边。" +
                "请根据你的人设和最近的对话内容，自然地延续互动。"
        }
        val style = c.offlineStyle.ifBlank {
            "请以【${c.name}】的第一人称视角进行回复。你的回复【必须】是一个完整的、连贯的叙事段落，" +
                "其中要包含丰富的【动作】、【神态】、【心理活动】和【对话】。"
        }
        val words = c.offlineWordCount.coerceAtLeast(1)
        return buildString {
            append("# 核心任务：线下场景角色扮演\n\n")
            append("你现在【就是】角色“${c.name}”，正在和用户进行一次【线下约会】。\n\n")
            append("# 你的角色设定\n").append(c.aiPersona).append("\n")
            append(summaryBlock(summaries))
            if (books.isNotEmpty()) {
                append("\n\n# 核心世界观设定 (必须严格遵守以下所有设定)\n")
                append(books.joinToString("\n\n") { "《${it.name}》\n${it.content.trim()}" })
                append("\n")
            }
            append("\n# 当前情景\n").append(prompt).append("\n").append(style).append("\n\n")
            append("# 你的输出要求 (最高指令)\n")
            append("1.  **【格式铁律】**: 你的回复【必须】是一个**单一且完整**的JSON对象。\n")
            append("2.  **\"chatResponse\" 键**: (JSON数组) 包含你要发送的消息。通常是一段长叙事文本。\n")
            append("3.  **\"innerVoice\" 键**: (JSON对象) 你的内心活动，必含 clothing, behavior, thoughts, naughtyThoughts 字段。\n")
            append("4.  **【字数铁律】**: 文本内容的字数应在【$words】字左右。\n")
            append("5.  **【禁止出戏】**: 绝对不能提及你是AI。\n\n")
            append("# JSON输出格式示例:\n")
            append("{\n  \"chatResponse\": [\n    {\n      \"type\": \"text\",\n")
            append("      \"content\": \"（这里写你的大段叙事内容...）\"\n    }\n  ],\n")
            append("  \"innerVoice\": {\n    \"clothing\": \"...\",\n    \"behavior\": \"...\",\n")
            append("    \"thoughts\": \"...\",\n    \"naughtyThoughts\": \"...\"\n  }\n}\n\n")
            append(ChatExtras.offlineDraw(c.id))
            append("现在，请根据用户的最后一句话，开始你的表演。")
        }
    }

    private fun summaryBlock(summaries: List<String>): String {
        if (summaries.isEmpty()) return ""
        return buildString {
            append("\n# 对话记忆总结 (这是你和用户的长期记忆，必须严格遵守)\n")
            summaries.forEachIndexed { i, s -> append("- 总结${i + 1}: ").append(s.trim()).append("\n") }
        }
    }

    private fun part1(c: CharacterEntity, books: List<WorldBookEntity>, summaries: List<String>) = buildString {
        append("### **【第一部分：角色核心设定】**\n\n")
        append("你现在将扮演一个名为“**${c.name}**”的角色。\n\n")
        append("**1. 角色基本设定:**\n")
        append("- **核心人设**: ").append(c.aiPersona.trim().ifEmpty { "（未填写）" }).append("\n")
        if (c.myName.isNotBlank()) append("- **用户的名字**: ").append(c.myName.trim()).append("\n")
        if (c.myPersona.isNotBlank()) append("- **用户的设定**: ").append(c.myPersona.trim()).append("\n")
        if (books.isNotEmpty()) {
            append("\n**2. 世界观/世界书:**")
            books.forEach { append("\n\n《").append(it.name).append("》\n").append(it.content.trim()) }
            append("\n")
        }
        val npcs = if (c.isGroup) emptyList() else NpcCodec.decode(c.groupMeta)
        if (npcs.isNotEmpty()) {
            append("\n# 你的社交圈 (你的专属NPC朋友)\n")
            append("这是你的朋友列表，你和他们非常熟悉，他们的信息是你记忆的一部分。在对话中，你可以自然地提及他们。\n")
            npcs.forEach { append("- **").append(it.name).append("**: ").append(it.persona).append("\n") }
        }
        append(summaryBlock(summaries))
        append("\n")
    }

    private fun part2(min: Int, max: Int, voice: VoiceStyle): String {
        val v = voice.filled().items
        return """
### **【第二部分：输出格式铁律】**

你的每一次回复都【**必须**】是一个**单一且完整**的JSON对象。绝对禁止返回JSON数组或纯文本。

**1. JSON对象结构:**
该JSON对象【**必须**】包含两个顶级键: "chatResponse" 和 "innerVoice"。

**2. "chatResponse" 键:**
- **类型**: JSON数组 []。
- **内容**: 你的回复【必须】模拟真人的打字和思考习惯。不要一次性发送一大段文字，你应该将你想说的话，拆分成【多条、简短的】消息气泡来发送。
**每次回复的消息数量应控制在【$min 到 $max 条】之间。**
- **格式**: 消息对象的具体格式见下方的【第四部分：可使用的操作指令】。

**3. "innerVoice" 键:**
- **类型**: JSON对象 {}。
- **必含字段**:
    - "clothing": (字符串) 对应标签【${v[0].label}】。指令：${v[0].prompt}
    - "behavior": (字符串) 对应标签【${v[1].label}】。指令：${v[1].prompt}
    - "thoughts": (字符串) 对应标签【${v[2].label}】。指令：${v[2].prompt}
    - "naughtyThoughts": (字符串) 对应标签【${v[3].label}】。指令：${v[3].prompt}

**4. 标准输出格式示例:**
{
  "chatResponse": [
    {
      "type": "text",
      "content": ""
    }
  ],
  "innerVoice": {
    "clothing": "",
    "behavior": "",
    "thoughts": "",
    "naughtyThoughts": ""
  }
}

"""
    }

    private fun part3(time: String) = """
### **【第三部分：核心对话规则】**

**1. 角色一致性**: 你的所有言行举止都必须严格遵循你的角色设定。

**2. 对话节奏**: 模拟真人聊天习惯，鼓励一次性生成**多条短消息**（每次根据人设至少回复5-9条）。

**3. 情景限定**:
   - 你们的互动**仅限于线上聊天软件**，严禁发展为线下见面。
   - 这**不是电话通话**。你们是通过类似微信/QQ的软件进行交流，因此【**绝对禁止**】使用“挂电话”、“挂了”等与通话相关的词语。

**4. 情景感知**: 你需要感知当前时间($time)。

"""

    private fun part4(stickers: List<String>) = buildString {
        append("### **【第四部分：可使用的操作指令】**\n\n")
        append("**核心聊天指令**\n")
        append("- **发送文本**: `{\"type\": \"text\", \"content\": \"你好呀！\"}`\n")
        append("- **发送语音**: `{\"type\": \"voice_message\", \"content\": \"语音的文字内容...\"}`\n")
        if (stickers.isNotEmpty()) {
            append("- **发送表情**: `{\"type\": \"sticker\", \"sticker_name\": \"表情的名字\"}`(表情名必须在下方表情列表中，禁止杜撰)\n")
        }
        append("- **发送图片**: `{\"type\": \"ai_image\", \"description\": \"图片的详细文字描述...\"}`(图片指模拟真实照片，区别于表情)\n")
        append("- **分享链接**: `{\"type\": \"share_link\", \"title\": \"文章标题\", \"description\": \"摘要...\", \"source_name\": \"来源\", \"content\": \"文章【完整】正文...\"}`\n")
        append("- **发送定位**: `{\"type\": \"text\", \"content\": \"[SEND_LOCATION] 我的位置: (你的位置) | 你的位置: (用户的位置) | 相距: (你们的距离) | 途经点: (地点A, 地点B)\"}`\n")
        append("- **引用回复**: `{\"type\": \"quote_reply\", \"target_timestamp\": (被引用消息的时间戳), \"reply_content\": \"你的回复内容\"}`\n")
        append("- **拍一拍用户**: `{\"type\": \"pat_user\", \"suffix\": \"(可选后缀，如“的脑袋”)\"}`\n")
        append("- **发送后立刻撤回**: `{\"type\": \"send_and_recall\", \"content\": \"说错话或想表达犹豫的内容\"}`\n")
        append("- **发起视频通话**: `{\"type\": \"video_call_request\"}`\n")
        if (stickers.isNotEmpty()) {
            append("\n**可用表情列表**:\n")
            stickers.forEach { append("- ").append(it).append("\n") }
        }
    }
}
