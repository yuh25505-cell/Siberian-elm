package com.baiyu.phone.data.entity

/** 消息的种类。数据库里存的就是这些文字。 */
object MessageType {
    const val TEXT = "text"
    const val VOICE = "voice_message"
    const val STICKER = "sticker"
    const val IMAGE = "ai_image"

    /** NovelAI 生成的图片。content 是 AI 写的英文提示词，extra 是图片路径。 */
    const val NAI_IMAGE = "naiimag"
    const val RECALLED = "recalled_message"
    const val PAT = "pat_message"
    const val NARRATIVE = "narrative"

    /** 情侣空间邀请卡片。extra 是状态：pending / accepted / rejected。 */
    const val LOVERS_INVITE = "lovers_space_invitation"

    /** 情侣空间解除卡片（“情侣空间已解除”）。我解除的靠右显示。 */
    const val LOVERS_DISCONNECT = "lovers_space_disconnect"

    /** 查岗线索卡片。content 是给AI看的整句话，extra 里是房间、物品、发现的内容。 */
    const val KK_ITEM = "kk_item_share"

    /** 角色更新状态。content 是聊天里显示的那句话，extra 是状态文字。 */
    const val STATUS = "status_update"

    /** 系统提示（比如“你创建了群聊…”“某某领取了红包”），显示在聊天中间；补充内容里有字的话是给AI看的提示。 */
    const val SYSTEM = "system_notice"

    /** 只给AI看的隐藏提示（比如“用户领取了红包”），不显示在聊天里，内容就是提示原文。 */
    const val HINT = "hidden_hint"

    /** 群聊红包。content 是祝福语，extra 里是红包的全部信息（见 RedPacketCodec）。 */
    const val RED_PACKET = "red_packet"

    /** 群聊投票。content 是投票问题，extra 里是选项、每个选项的投票人、是否已结束（见 PollCodec）。 */
    const val POLL = "poll"

    /** 转账卡片。content 是备注，extra 里是金额、状态、是否退款（见 TransferCodec）。 */
    const val TRANSFER = "transfer"

    /** 外卖代付卡片。content 是商品信息，extra 里是金额、状态、截止时间、付款人（见 WaimaiCodec）。 */
    const val WAIMAI = "waimai_request"

    /** 我给角色点外卖的通知卡片。extra 里是菜名、图片、点餐人、备注；给AI看的话另存一条隐藏提示。 */
    const val ELEME = "eleme_order_notification"

    /** 线下模式下AI回的一大段叙事，显示成整宽卡片。 */
    const val OFFLINE = "offline_text"

    /** 角色的心声（服装/行为/心声/坏心思），不显示在聊天里，单独存着。 */
    const val INNER_VOICE = "inner_voice"

    /** 记忆总结，不显示在聊天里；补充内容里存的是这条总结覆盖到的最后一条消息的时间。 */
    const val SUMMARY = "summary"
}
