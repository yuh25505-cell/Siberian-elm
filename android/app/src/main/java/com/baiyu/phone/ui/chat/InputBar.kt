package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.domain.template.DEFAULT_INPUT
import com.baiyu.phone.domain.template.InputPart

/**
 * 和网页版一样：“发送”只把消息放进聊天；要让AI回复，点“等待回复”。
 * replyLabel 不为空时，输入框上方显示引用预览条；panel 不为空时，输入框下面展开表情面板。
 * parts 是模板排好的部件顺序（从左到右）；atBottom 为 false 表示输入栏被模板挪到了别处，不再给底部导航条留空。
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .then(if (atBottom) Modifier.navigationBarsPadding() else Modifier)
    ) {
        if (replyLabel != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = replyLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "✕",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onCancelReply).padding(8.dp)
                )
            }
        }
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
                        modifier = Modifier.clickable(onClick = onPlus).padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                    InputPart.FIELD -> Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        BasicTextField(
                            value = text,
                            onValueChange = { text = it },
                            maxLines = 6,
                            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { if (it.isFocused) onFocus() }
                        )
                    }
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
                        TextButton(
                            enabled = text.isNotBlank(),
                            onClick = {
                                onSend(text.trim())
                                text = ""
                            }
                        ) { Text("发送", fontSize = 16.sp) }
                    }
                }
            }
        }
        panel?.invoke()
    }
}
