package com.baiyu.phone.ui.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** 上排按钮点了什么，交给 AttachMenu 直接打开对应功能；null 表示打开“更多”列表。 */
internal object AttachPick {
    private var value: String? = null
    fun set(v: String?) { value = v }
    fun take(): String? = value.also { value = null }
}

/** “重新生成回复”按钮要做的事，由聊天页提供；没提供时不显示这个按钮。 */
internal val LocalReroll = staticCompositionLocalOf<(() -> Unit)?> { null }

/** “发送照片”：直接填文字描述。 */
internal val LocalDescribePhoto = staticCompositionLocalOf<(() -> Unit)?> { null }

/** “上传图片”：直接选图片。 */
internal val LocalUploadImage = staticCompositionLocalOf<(() -> Unit)?> { null }

/** 图标路径照抄网页版（24×24）。 */
private class ToolIcon(val label: String, val line: String, val width: Float = 2f, val fill: String = "")

private val ICONS = mapOf(
    "sticker" to ToolIcon("表情面板", "M12 5V19M5 12H19"),
    "reroll" to ToolIcon("重新生成回复", "M23 4V10H17 M20.49 15a9 9 0 1 1-2.12-9.36L23 10"),
    "photo" to ToolIcon("发送照片", "M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z M16 13a4 4 0 1 1-8 0a4 4 0 1 1 8 0"),
    "upload" to ToolIcon("上传图片", "M21 3.5H3C2.44772 3.5 2 3.94772 2 4.5V19.5C2 20.0523 2.44772 20.5 3 20.5H21C21.5523 20.5 22 20.0523 22 19.5V4.5C22 3.94772 21.5523 3.5 21 3.5Z M16.5 13.5C17.6046 13.5 18.5 12.6046 18.5 11.5C18.5 10.3954 17.6046 9.5 16.5 9.5C15.3954 9.5 14.5 10.3954 14.5 11.5C14.5 12.6046 15.3954 13.5 16.5 13.5Z M22 14.5L18 10.5L10.3333 18.5M12.5 16L9 12.5L2 19.5"),
    "transfer" to ToolIcon("转账", "M7 4L12 12L17 4M12 12V20M8 10H16M8 13H16"),
    "voice" to ToolIcon("发送语音", "M12 1a3 3 0 0 0-3 3v8a3 3 0 0 0 6 0V4a3 3 0 0 0-3-3z M19 10v2a7 7 0 0 1-14 0v-2 M12 19v4 M8 23h8"),
    "waimai" to ToolIcon("发起外卖请求", "M6 2L3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4z M3 6H21 M16 10a4 4 0 0 1-8 0"),
    "call" to ToolIcon("视频通话", "M23 7L16 12L23 17Z M3 5h11a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z"),
    "groupCall" to ToolIcon("群视频通话", "M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2 M13 7a4 4 0 1 1-8 0a4 4 0 1 1 8 0 M23 21v-2a4 4 0 0 0-3-3.87 M16 3.13a4 4 0 0 1 0 7.75"),
    "poll" to ToolIcon("发起投票", "M8 6h10 M6 6h.01 M8 12h10 M6 12h.01 M8 18h10 M6 18h.01"),
    "link" to ToolIcon("分享链接", "M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.72 M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.72-1.72"),
    "location" to ToolIcon("发送定位", "M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z M15 10a3 3 0 1 1-6 0a3 3 0 1 1 6 0"),
    "timeline" to ToolIcon("时间轴/存档", "M15 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0 M12 21v-6 M12 9V3 M7 3.3a9.8 9.8 0 0 0-4.7 8.7c0 5.5 4.5 10 10 10s10-4.5 10-10a9.8 9.8 0 0 0-4.7-8.7"),
    "tarot" to ToolIcon(
        "塔罗占卜",
        "M7 6.5L4 7.5V17.5L7 16.5V6.5Z M17 6.5L20 7.5V17.5L17 16.5V6.5Z M8.5 5h7a1.5 1.5 0 0 1 1.5 1.5v12a1.5 1.5 0 0 1-1.5 1.5h-7a1.5 1.5 0 0 1-1.5-1.5v-12a1.5 1.5 0 0 1 1.5-1.5z",
        2.6f,
        "M12 9.5L13.12 11.79L15.61 12.17L13.8 13.92L14.24 16.4L12 15.2L9.76 16.4L10.2 13.92L8.39 12.17L10.88 11.79L12 9.5Z"
    ),
    "pet" to ToolIcon(
        "我的宠物",
        "M3.5 14.5C3.5 20.5 20.5 20.5 20.5 14.5C20.5 9 17.5 5.5 12.5 8.7C6.5 4.5 3.5 9 3.5 14.5Z M4.5 14.3L2.5 13.3 M4.5 15.7L2.5 16.7 M19.5 14.3L21.5 13.3 M19.5 15.7L21.5 16.7",
        2.6f,
        "M10 15a1.5 1.5 0 1 1-3 0a1.5 1.5 0 1 1 3 0z M17 15a1.5 1.5 0 1 1-3 0a1.5 1.5 0 1 1 3 0z"
    ),
    "aurora" to ToolIcon("漫游共赏", "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0 M15 9L9 15M9 9L15 15 M12 8V16"),
    "more" to ToolIcon("更多", "M5 12h.01 M12 12h.01 M19 12h.01", 3f)
)

@Composable
private fun RoundTool(key: String, tint: Color, onClick: () -> Unit) {
    val icon = ICONS.getValue(key)
    val line = remember(key) { PathParser().parsePathString(icon.line).toPath() }
    val fill = remember(key) { PathParser().parsePathString(icon.fill).toPath() }
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = icon.label },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(22.dp)) {
            scale(size.width / 24f, pivot = Offset.Zero) {
                drawPath(line, tint, style = Stroke(icon.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                if (icon.fill.isNotEmpty()) drawPath(fill, tint)
            }
        }
    }
}

/** 输入框上面那排可左右滑的圆按钮，顺序和网页版一样，单聊和群聊显示的不同。 */
@Composable
internal fun ChatToolRow(
    isGroup: Boolean,
    stickerOpen: Boolean,
    onToggleStickers: () -> Unit,
    onPick: (String?) -> Unit,
    onSend: (String) -> Unit
) {
    val normal = MaterialTheme.colorScheme.onSurface
    val reroll = LocalReroll.current
    val describe = LocalDescribePhoto.current
    val upload = LocalUploadImage.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RoundTool("sticker", if (stickerOpen) MaterialTheme.colorScheme.primary else normal, onToggleStickers)
        if (reroll != null) RoundTool("reroll", normal, reroll)
        QuickReplyButton(onSend)
        RoundTool("photo", normal) { if (describe != null) describe() else onPick("photo") }
        if (upload != null) RoundTool("upload", normal, upload)
        val keys = buildList {
            addAll(listOf("transfer", "voice", "waimai"))
            add(if (isGroup) "groupCall" else "call")
            if (isGroup) add("poll")
            addAll(listOf("link", "location", "timeline", "tarot"))
            if (!isGroup) add("pet")
            addAll(listOf("aurora", "more"))
        }
        keys.forEach { k -> RoundTool(k, normal) { onPick(k.takeIf { it != "more" }) } }
    }
}
