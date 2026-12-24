package com.baiyu.phone.domain.reply

import com.baiyu.phone.data.entity.MessageType

/** 把一条消息变成一行短文字：用于对话列表预览、引用预览条。 */
object BubblePreview {
    fun of(type: String, content: String): String = when (type) {
        MessageType.VOICE -> "[语音]"
        MessageType.STICKER -> "[表情]"
        MessageType.IMAGE, MessageType.NAI_IMAGE -> "[图片]"
        MessageType.TRANSFER -> "[转账]"
        MessageType.WAIMAI -> "[外卖代付]"
        MessageType.RED_PACKET -> "[红包]"
        MessageType.POLL -> "[投票]"
        MessageType.LOVERS_INVITE -> "[情侣空间邀请]"
        else -> content
    }

    /** 引用预览条用：最多 50 个字，超出加省略号。 */
    fun snippet(type: String, content: String): String {
        val s = of(type, content)
        return if (s.length > 50) s.take(50) + "..." else s
    }
}
