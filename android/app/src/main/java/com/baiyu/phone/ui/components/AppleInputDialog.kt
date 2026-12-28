package com.baiyu.phone.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * 苹果风格的输入弹窗：一个标题，一个输入框，取消/确认。multiline 为 true 时可输入多行。
 * allowBlank 为 true 时空着也能确认；“编辑对方状态”清空要变回“在线”，所以默认允许。
 */
@Composable
fun AppleInputDialog(
    title: String,
    initial: String,
    confirmText: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    multiline: Boolean = false,
    allowBlank: Boolean = title == "编辑对方状态",
    preview: (@Composable () -> Unit)? = null,
    message: String? = null
) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(120)
        runCatching { focus.requestFocus() }
    }

    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("取消", onClick = onDismiss),
            AppleAction(confirmText, AppleAction.Style.Bold) {
                if (allowBlank || text.isNotBlank()) onConfirm(text)
            }
        )
    ) {
        Text(text = title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        if (message != null) {
            Text(text = message, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        }
        preview?.invoke()
        Box(
            modifier = Modifier
                .padding(top = 16.dp)
                .fillMaxWidth()
                .heightIn(max = if (multiline) 220.dp else 60.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                .padding(8.dp)
        ) {
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = !multiline,
                maxLines = if (multiline) 10 else 1,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
        }
    }
}
