package com.baiyu.phone.ui.chat

import androidx.compose.runtime.Composable
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

/** 输入框左边“＋”点开的菜单：发照片、发语音。 */
@Composable
fun AttachMenu(onPhoto: () -> Unit, onVoice: () -> Unit, onDismiss: () -> Unit) {
    AppleDialog(
        title = "发送",
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("照片", onClick = onPhoto),
            AppleAction("语音", onClick = onVoice),
            AppleAction("取消", AppleAction.Style.Bold, onDismiss)
        )
    )
}
