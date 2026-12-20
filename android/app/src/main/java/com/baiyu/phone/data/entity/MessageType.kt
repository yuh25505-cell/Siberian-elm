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

    /** 系统提示（比如“你创建了群聊…”），显示在聊天中间，不发给AI。 */
    const val SYSTEM = "system_notice"

    /** 转账卡片。content 是备注，extra 里是金额、状态、是否退款（见 TransferCodec）。 */
    const val TRANSFER = "transfer"

    /** 线下模式下AI回的一大段叙事，显示成整宽卡片。 */
    const val OFFLINE = "offline_text"

    /** 角色的心声（服装/行为/心声/坏心思），不显示在聊天里，单独存着。 */
    const val INNER_VOICE = "inner_voice"

    /** 记忆总结，不显示在聊天里；补充内容里存的是这条总结覆盖到的最后一条消息的时间。 */
    const val SUMMARY = "summary"
}
