package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.domain.template.DEFAULT_TEMPLATE
import com.baiyu.phone.domain.template.parseTemplate
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.ScreenTopBar

/** 整页编辑模板。写错了不保存，原来能用的样子不变。saved 为空表示正在用默认模板。 */
@Composable
internal fun TemplateEditor(saved: String, onSave: (String) -> Unit, onClose: () -> Unit) {
    val start = saved.ifBlank { DEFAULT_TEMPLATE }
    var text by rememberSaveable { mutableStateOf(start) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }
    val leave: () -> Unit = {
        if (text == start) {
            onClose()
        } else {
            confirmLeave = true
        }
    }

    Dialog(
        onDismissRequest = leave,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                ScreenTopBar(
                    title = "页面模板",
                    leading = { TextButton(onClick = leave) { Text("取消", fontSize = 17.sp) } },
                    trailing = {
                        TextButton(onClick = {
                            try {
                                parseTemplate(text)
                                onSave(if (text.trim() == DEFAULT_TEMPLATE) "" else text)
                                onClose()
                            } catch (e: Exception) {
                                error = e.message
                            }
                        }) { Text("保存", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                    }
                )
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        fontFamily = FontFamily.Monospace
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(12.dp)
                )
            }
        }
    }

    error?.let {
        AppleDialog(
            title = "模板有错",
            message = it,
            onDismiss = { error = null },
            actions = listOf(AppleAction("好") { error = null })
        )
    }
    if (confirmLeave) {
        AppleDialog(
            title = "放弃修改？",
            message = "刚改的内容不会保存",
            onDismiss = { confirmLeave = false },
            actions = listOf(
                AppleAction("取消") { confirmLeave = false },
                AppleAction("放弃", AppleAction.Style.Destructive) { onClose() }
            )
        )
    }
}
