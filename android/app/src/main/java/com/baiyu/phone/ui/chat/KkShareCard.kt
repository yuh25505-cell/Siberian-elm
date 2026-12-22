package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.ui.forum.ForumPostOverlay
import org.json.JSONObject

/**
 * 分享卡片：查岗线索、转发的帖子、分享的连载。
 * extra 里有 head/foot 就用它们，没有就按查岗线索显示；book 为 true 时左边带书脊。
 * extra 里有 postId 且 openable 时，点一下打开那篇帖子。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KkShareCard(m: MessageEntity, onTap: () -> Unit, onLongPress: () -> Unit, openable: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val info = remember(m.extra) { runCatching { JSONObject(m.extra) }.getOrDefault(JSONObject()) }
    val head = info.optString("head").ifBlank { "🔍 查岗线索：${info.optString("item")}" }
    val foot = info.optString("foot").ifBlank { "来源：${info.optString("area")}" }
    val meta = info.optString("meta")
    val postId = info.optString("postId")
    var opened by remember(m.extra) { mutableStateOf(false) }
    // 帖子打开时固定住这条消息，聊天来了新回复也不会把帖子页关掉
    val pinnable = LocalPinnableContainer.current
    DisposableEffect(opened, pinnable) {
        val handle = if (opened) pinnable?.pin() else null
        onDispose { handle?.release() }
    }
    Row(
        Modifier.width(232.dp).height(IntrinsicSize.Min).clip(RoundedCornerShape(18.dp)).background(colors.surface)
            .combinedClickable(
                onClick = { if (openable && postId.isNotBlank()) opened = true else onTap() },
                onLongClick = onLongPress
            )
    ) {
        if (info.optBoolean("book")) Box(Modifier.width(10.dp).fillMaxHeight().background(colors.primary))
        Column(Modifier.weight(1f)) {
            Text(
                head,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
            if (meta.isNotBlank()) {
                Text(meta, fontSize = 12.sp, color = colors.onSurfaceVariant, modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp))
            }
            HorizontalDivider(color = colors.outlineVariant)
            Text(
                info.optString("content", m.content),
                fontSize = 15.sp,
                lineHeight = 21.sp,
                color = colors.onSurface,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
            HorizontalDivider(color = colors.outlineVariant)
            Text(
                foot,
                fontSize = 12.sp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
    if (opened) ForumPostOverlay(postId) { opened = false }
}
