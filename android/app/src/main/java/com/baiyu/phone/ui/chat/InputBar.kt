package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.domain.template.DEFAULT_INPUT
import com.baiyu.phone.domain.template.InputPart
import kotlinx.coroutines.delay

private const val WAIT_ICON = "https://i.postimg.cc/q72zq80N/ECE92-BBC-BE57-48-E9-BB2-C-345-B6019-C4-B2.png"

/**
 * 和网页版一样：“发送”只把消息放进聊天；要让AI回复，点“等待回复”。
 * replyLabel 不为空时，输入框上方显示引用预览条；panel 不为空时，输入框下面展开表情面板。
 * parts 是模板排好的部件顺序；没改过模板时用网页版布局（上排圆按钮，下排输入框、等待回复、发送）。
 * atBottom 为 false 表示输入栏被模板挪到了别处，不再给底部导航条留空。
 */
@Composable
fun InputBar(
    busy: Boolean,
    replyLabel: String?,
    stickerOpen: Boolean,
    onCancelReply: () -> Unit,
    onPlus: () -> Unit,
    onToggleStickers: () -> Unit,
    onFocus: () -> Unit,
    onSend: (String) -> Unit,
    onWait: () -> Unit,
    onStop: () -> Unit,
    panel: (@Composable () -> Unit)? = null,
    parts: List<InputPart> = DEFAULT_INPUT,
    atBottom: Boolean = true
) {
    var text by rememberSaveable { mutableStateOf("") }
    val web = parts == DEFAULT_INPUT
    val app = LocalContext.current.applicationContext as BaiyuApp
    val isGroup by produceState(false) {
        // 当前聊天编号要等页面切换完才会记下来。
        while (AppState.openChatId == null) delay(50)
        val id = AppState.openChatId
        value = app.db.characterDao().list().any { it.id == id && it.isGroup }
    }
    val dark = webDark()

    @Composable
    fun field(modifier: Modifier) {
        Box(
            modifier
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .heightIn(min = 40.dp)
                .padding(horizontal = 15.dp, vertical = 10.dp)
        ) {
            if (text.isEmpty()) Text("输入消息...", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                maxLines = 4,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) onFocus() }
            )
        }
    }

    fun send() {
        if (text.isNotBlank()) {
            onSend(text.trim())
            text = ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (dark) Color(0xD91C1C1E) else Color(0xCCF7F7F7))
            .then(if (atBottom) Modifier.navigationBarsPadding() else Modifier)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (replyLabel != null) {
            val accent = MaterialTheme.colorScheme.primary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (dark) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.05f))
                    .drawBehind { drawRect(accent, size = Size(3.dp.toPx(), size.height)) }
                    .padding(start = 15.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = replyLabel.substringBefore(": ") + ":",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = replyLabel.substringAfter(": ", ""),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "×",
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onCancelReply).padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        if (web) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                ChatToolRow(
                    isGroup = isGroup,
                    stickerOpen = stickerOpen,
                    onToggleStickers = onToggleStickers,
                    onPick = { AttachPick.set(it); onPlus() },
                    onSend = onSend
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    field(Modifier.weight(1f))
                    Box(
                        Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClick = if (busy) onStop else onWait)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (busy) {
                            Text("停止", fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                        } else {
                            AsyncImage(model = WAIT_ICON, contentDescription = "等待回复", modifier = Modifier.size(22.dp))
                        }
                    }
                    if (!busy) {
                        Box(
                            Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable { send() }
                                .padding(horizontal = 15.dp),
                            contentAlignment = Alignment.Center
                        ) { Text("发送", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                parts.forEach { part ->
                    when (part) {
                        InputPart.PLUS -> Text(
                            text = "＋",
                            fontSize = 24.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { AttachPick.set(null); onPlus() }.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                        InputPart.FIELD -> field(Modifier.weight(1f))
                        InputPart.QUICK -> QuickReplyButton(onSend)
                        InputPart.EMOJI -> Text(
                            text = "☺",
                            fontSize = 24.sp,
                            color = if (stickerOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clickable(onClick = onToggleStickers).padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                        InputPart.WAIT -> if (busy) {
                            TextButton(onClick = onStop) { Text("停止", fontSize = 16.sp) }
                        } else {
                            TextButton(onClick = onWait) { Text("等待回复", fontSize = 15.sp) }
                        }
                        InputPart.SEND -> if (!busy) {
                            TextButton(enabled = text.isNotBlank(), onClick = { send() }) { Text("发送", fontSize = 16.sp) }
                        }
                    }
                }
            }
        }
        panel?.invoke()
    }
}
