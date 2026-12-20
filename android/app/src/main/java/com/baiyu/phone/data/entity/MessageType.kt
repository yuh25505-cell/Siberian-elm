package com.baiyu.phone.data.entity

/** 消息的种类。数据库里存的就是这些文字。 */
object MessageType {
    const val TEXT = "text"
    const val VOICE = "voice_message"
    const val STICKER = "sticker"
    const val IMAGE = "ai_image"
    const val RECALLED = "recalled_message"
    const val PAT = "pat_message"
    const val NARRATIVE = "narrative"

    /** 角色的心声（服装/行为/心声/坏心思），不显示在聊天里，单独存着。 */
    const val INNER_VOICE = "inner_voice"
}
