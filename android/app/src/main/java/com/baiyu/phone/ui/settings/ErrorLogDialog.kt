package com.baiyu.phone.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.settings.ErrorLog
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialogFrame

/** 报错记录弹窗：查看、一键复制、清空。 */
@Composable
fun ErrorLogDialog(onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var log by remember { mutableStateOf(ErrorLog.read()) }
    var copied by remember { mutableStateOf(false) }
    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = buildList {
            if (log.isNotEmpty()) {
                add(AppleAction(if (copied) "已复制" else "一键复制报错") {
                    clipboard.setText(AnnotatedString(log))
                    copied = true
                })
                add(AppleAction("清空", AppleAction.Style.Destructive) {
                    ErrorLog.set("")
                    log = ""
                })
            }
            add(AppleAction("关闭", AppleAction.Style.Bold, onDismiss))
        }
    ) {
        Text("报错记录", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        SelectionContainer(
            Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState())
        ) {
            Text(
                log.ifEmpty { "没有检测到任何报错" },
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
