package com.baiyu.phone.ui.chat

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.baiyu.phone.ui.components.HeaderBack
import com.baiyu.phone.ui.components.HeaderIconButton
import com.baiyu.phone.ui.components.StrokeIcon
import com.baiyu.phone.ui.components.webHeaderBg

private val HEART = listOf("M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z")
private val NOTICE = listOf("M5 3H19A2 2 0 0 1 21 5V19A2 2 0 0 1 19 21H5A2 2 0 0 1 3 19V5A2 2 0 0 1 5 3Z", "M7 15H17")
private const val LISTEN_URL = "https://i.postimg.cc/CxjpF6gK/yi-qi-ting.png"
private const val SETTINGS_URL = "https://i.postimg.cc/bvPq64cv/CCA834-BA-5-A90-408-D-94-FA-7-EE156-B6-A765.png"
private val TYPING = setOf("对方正在输入...", "对方正在赴约中...", "成员正在输入...")

@Composable
private fun RemoteIcon(url: String, fallback: String) {
    SubcomposeAsyncImage(
        model = url,
        contentDescription = fallback,
        contentScale = ContentScale.Fit,
        modifier = Modifier.height(26.dp),
        error = { Text(fallback, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary) }
    )
}

/** 网页版顶栏右边的图标：心声（单聊）、一起听、聊天设置；群聊的公告图标可放在名字旁或这里。 */
@Composable
internal fun WebChatActions(
    isGroup: Boolean,
    noticeInline: Boolean,
    onNotice: () -> Unit,
    onVoice: () -> Unit,
    onListen: () -> Unit,
    onSettings: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        if (isGroup && !noticeInline) {
            HeaderIconButton(onNotice) {
                StrokeIcon(NOTICE, 20.dp, MaterialTheme.colorScheme.primary)
            }
        }
        if (!isGroup) {
            HeaderIconButton(onVoice) {
                StrokeIcon(HEART, 24.dp, Color(0xFFFFC3D0), 1.5f, Color(0xFFFF4D6D))
            }
        }
        HeaderIconButton(onListen) { RemoteIcon(LISTEN_URL, "一起听") }
        HeaderIconButton(onSettings) { RemoteIcon(SETTINGS_URL, "设置") }
    }
}

/** 正在输入时名字变成灰色斜体并慢慢闪，和网页版一样。 */
@Composable
private fun BarTitle(title: String, modifier: Modifier) {
    val typing = title in TYPING
    val shade = if (typing) {
        val transition = rememberInfiniteTransition(label = "typing")
        val value by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.6f,
            animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
            label = "pulse"
        )
        value
    } else {
        1f
    }
    Text(
        text = title,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        fontStyle = if (typing) FontStyle.Italic else FontStyle.Normal,
        color = if (typing) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.alpha(shade)
    )
}

/** 聊天页默认顶栏：和网页版一样，左边返回，中间名字和状态，右边几个图标。 */
@Composable
internal fun WebChatTopBar(
    title: String,
    isGroup: Boolean,
    statusLine: (@Composable () -> Unit)?,
    onTitle: (() -> Unit)?,
    onNotice: () -> Unit,
    onVoice: () -> Unit,
    onListen: () -> Unit,
    onSettings: () -> Unit
) {
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    Box(
        Modifier.fillMaxWidth().background(webHeaderBg()).padding(horizontal = 15.dp, vertical = 8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().height(40.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeaderBack { back?.onBackPressed() }
            WebChatActions(isGroup, true, onNotice, onVoice, onListen, onSettings)
        }
        Column(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.4f)
                .then(if (onTitle != null) Modifier.clickable(onClick = onTitle) else Modifier),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BarTitle(title, Modifier.weight(1f, fill = false))
                if (isGroup) {
                    Spacer(Modifier.size(5.dp))
                    HeaderIconButton(onNotice, size = 30.dp) {
                        StrokeIcon(NOTICE, 20.dp, MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (statusLine != null) {
                Spacer(Modifier.height(2.dp))
                statusLine()
            }
        }
    }
}

@Composable
private fun BarText(text: String, color: Color, onClick: () -> Unit) {
    Text(text, fontSize = 16.sp, color = color, modifier = Modifier.clickable(onClick = onClick).padding(8.dp))
}

/** 多选时的顶栏：取消、已选条数、收藏、分享、删除。 */
@Composable
internal fun WebSelectionBar(
    count: Int,
    onCancel: () -> Unit,
    onFavorite: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        Modifier.fillMaxWidth().background(webHeaderBg()).padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().height(40.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BarText("取消", accent, onCancel)
            Row {
                BarText("收藏", accent, onFavorite)
                BarText("分享", accent, onShare)
                BarText("删除", Color(0xFFFF3B30), onDelete)
            }
        }
        Text(
            "已选 $count 条",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}
