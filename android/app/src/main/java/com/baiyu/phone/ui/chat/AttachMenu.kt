package com.baiyu.phone.ui.chat

import androidx.compose.runtime.Composable
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

/** 输入框左边“＋”点开的菜单：发照片、发语音、转账、拍一拍。 */
@Composable
fun AttachMenu(
    onPhoto: () -> Unit,
    onVoice: () -> Unit,
    onTransfer: () -> Unit,
    onPat: () -> Unit,
    onDismiss: () -> Unit
) {
    AppleDialog(
        title = "发送",
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("照片", onClick = onPhoto),
            AppleAction("语音", onClick = onVoice),
            AppleAction("转账", onClick = onTransfer),
            AppleAction("拍一拍", onClick = onPat),
            AppleAction("取消", AppleAction.Style.Bold, onDismiss)
        )
    )
}
