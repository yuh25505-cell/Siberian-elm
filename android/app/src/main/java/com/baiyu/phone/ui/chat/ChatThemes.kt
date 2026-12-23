package com.baiyu.phone.ui.chat

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.baiyu.phone.data.settings.ChatLook

/** 气泡配色：颜色和网页版一致。 */
data class ChatTheme(
    val id: String,
    val name: String,
    val mine: Color,
    val mineText: Color,
    val other: Color,
    val otherText: Color
)

val CHAT_THEMES = listOf(
    ChatTheme("pink_blue", "粉蓝", Color(0xFFFFF0F6), Color(0xFF432531), Color(0xFFEFF7FF), Color(0xFF263A4E)),
    ChatTheme("blue_white", "蓝白", Color(0xFFEFF7FF), Color(0xFF263A4E), Color(0xFFF8F9FA), Color(0xFF383D41)),
    ChatTheme("purple_yellow", "紫黄", Color(0xFFFAF7FF), Color(0xFF827693), Color(0xFFFFFDE4), Color(0xFF5C4033)),
    ChatTheme("black_white", "黑白", Color(0xFF343A40), Color(0xFFF8F9FA), Color(0xFFF8F9FA), Color(0xFF343A40)),
    ChatTheme("yellow_white", "黄白", Color(0xFFFFEB3B), Color(0xFF5D4037), Color(0xFFF8F9FA), Color(0xFF383D41)),
    ChatTheme("red_black", "红黑", Color(0xFFC62828), Color(0xFFFFFFFF), Color(0xFF212121), Color(0xFFFFFFFF)),
    ChatTheme("blue_yellow", "蓝黄", Color(0xFFA0D2EB), Color(0xFF153243), Color(0xFFFEF9E7), Color(0xFF5D4037)),
    ChatTheme("pink_yellow", "粉黄", Color(0xFFFFF0F6), Color(0xFF432531), Color(0xFFFEF9E7), Color(0xFF5D4037)),
    ChatTheme("pink_purple", "粉紫", Color(0xFFFFF0F6), Color(0xFFA78396), Color(0xFFFAF7FF), Color(0xFF827693)),
    ChatTheme("gray_white", "灰白", Color(0xFFE9ECEF), Color(0xFF495057), Color(0xFFF8F9FA), Color(0xFF383D41)),
    ChatTheme("blue_green", "蓝绿", Color(0xFFD1ECF1), Color(0xFF0C5460), Color(0xFFD4EDDA), Color(0xFF155724)),
    ChatTheme("pink_white", "粉白", Color(0xFFFFF0F6), Color(0xFFA78396), Color(0xFFF8F9FA), Color(0xFF383D41)),
    ChatTheme("pink_black", "粉黑", Color(0xFFF8BBD0), Color(0xFF5B2C6F), Color(0xFF343A40), Color(0xFFF8F9FA)),
    ChatTheme("pink_green", "粉绿", Color(0xFFF8BBD0), Color(0xFF5B2C6F), Color(0xFFC8E6C9), Color(0xFF1B5E20)),
    ChatTheme("green_black", "绿黑", Color(0xFFD4EDDA), Color(0xFF155724), Color(0xFF343A40), Color(0xFFF8F9FA))
)

fun chatTheme(id: String): ChatTheme? = CHAT_THEMES.firstOrNull { it.id == id }

/** 当前聊天的外观，气泡从这里取颜色和字号。 */
val LocalChatLook = staticCompositionLocalOf { ChatLook() }
