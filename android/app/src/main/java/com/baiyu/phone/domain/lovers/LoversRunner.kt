package com.baiyu.phone.domain.lovers

import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.settings.ApiConfig
import com.baiyu.phone.net.ChatClient
import java.io.IOException

/** 恋人空间的AI请求：回情书、回答问题。 */
class LoversRunner(private val client: ChatClient) {

    suspend fun replyLetter(cfg: ApiConfig, c: CharacterEntity, letter: String): String =
        ask(cfg, c, "用户刚刚在情侣空间给你写了一封情书，内容是：“$letter”。请你根据人设给用户写一封回信。只输出回信正文。")

    suspend fun answer(cfg: ApiConfig, c: CharacterEntity, question: String): String =
        ask(cfg, c, "用户在情侣空间向你提了一个问题：“$question”。请你根据人设回答。只输出回答内容。")

    private suspend fun ask(cfg: ApiConfig, c: CharacterEntity, task: String): String {
        val system = """
你扮演“${c.name}”，和用户是情侣。
你的人设：${c.aiPersona}
用户（${c.myName.ifBlank { "我" }}）的人设：${c.myPersona}
""".trimIndent()
        val text = client.complete(cfg, system, listOf("user" to task)).trim()
        if (text.isEmpty()) throw IOException("对方没有回应")
        return text
    }
}
