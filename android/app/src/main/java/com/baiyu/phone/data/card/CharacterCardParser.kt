package com.baiyu.phone.data.card

import org.json.JSONObject
import java.util.Base64

data class ParsedCard(
    val name: String,
    val persona: String,
    val firstMessage: String,
    val bookEntries: List<Pair<String, String>>
)

/** 只负责把角色卡（PNG 或 JSON）读成 ParsedCard，不碰数据库。 */
object CharacterCardParser {

    private val PNG_SIGNATURE = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    )

    fun isPng(bytes: ByteArray): Boolean =
        bytes.size > 8 && PNG_SIGNATURE.indices.all { bytes[it] == PNG_SIGNATURE[it] }

    fun parse(bytes: ByteArray): ParsedCard? {
        val json: String? = if (isPng(bytes)) {
            readPngText(bytes)
        } else {
            bytes.toString(Charsets.UTF_8).trim().removePrefix("\uFEFF")
        }
        if (json.isNullOrBlank()) return null
        val root = try {
            JSONObject(json)
        } catch (e: Exception) {
            return null
        }
        val data = root.optJSONObject("data") ?: root
        val name = data.optString("name").trim()
        val description = data.optString("description")
        if (name.isBlank() && description.isBlank()) return null

        val persona = listOf(
            "" to description,
            "性格：" to data.optString("personality"),
            "场景：" to data.optString("scenario"),
            "对话示例：\n" to data.optString("mes_example")
        ).filter { it.second.isNotBlank() }
            .joinToString("\n\n") { it.first + it.second.trim() }

        return ParsedCard(
            name = name.ifBlank { "未命名角色" },
            persona = persona,
            firstMessage = data.optString("first_mes").trim(),
            bookEntries = readBook(data)
        )
    }

    private fun readBook(data: JSONObject): List<Pair<String, String>> {
        val entries = data.optJSONObject("character_book")?.optJSONArray("entries")
            ?: return emptyList()
        val result = mutableListOf<Pair<String, String>>()
        for (i in 0 until entries.length()) {
            val e = entries.optJSONObject(i) ?: continue
            if (e.has("enabled") && !e.optBoolean("enabled", true)) continue
            val content = e.optString("content").trim()
            if (content.isBlank()) continue
            val title = e.optString("comment").ifBlank { e.optString("name") }
                .ifBlank { "条目${i + 1}" }
            result.add(title to content)
        }
        return result
    }

    private fun readPngText(bytes: ByteArray): String? {
        var pos = 8
        var fallback: String? = null
        while (pos + 12 <= bytes.size) {
            val len = readInt(bytes, pos)
            if (len < 0 || pos + 12L + len > bytes.size) break
            val type = String(bytes, pos + 4, 4, Charsets.ISO_8859_1)
            if (type == "tEXt") {
                val start = pos + 8
                val end = start + len
                var zero = start
                while (zero < end && bytes[zero] != 0.toByte()) zero++
                if (zero < end) {
                    val keyword = String(bytes, start, zero - start, Charsets.ISO_8859_1)
                    if (keyword == "chara" || keyword == "ccv3") {
                        val text = String(bytes, zero + 1, end - zero - 1, Charsets.ISO_8859_1)
                        val decoded = try {
                            String(Base64.getMimeDecoder().decode(text), Charsets.UTF_8)
                        } catch (e: Exception) {
                            null
                        }
                        if (decoded != null) {
                            if (keyword == "chara") return decoded
                            fallback = decoded
                        }
                    }
                }
            }
            if (type == "IEND") break
            pos += 12 + len
        }
        return fallback
    }

    private fun readInt(b: ByteArray, p: Int): Int =
        ((b[p].toInt() and 0xFF) shl 24) or
            ((b[p + 1].toInt() and 0xFF) shl 16) or
            ((b[p + 2].toInt() and 0xFF) shl 8) or
            (b[p + 3].toInt() and 0xFF)
}
