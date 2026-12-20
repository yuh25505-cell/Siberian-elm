package com.baiyu.phone.ui.chat

import androidx.compose.runtime.Composable
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

/** 输入框左边“＋”点开的菜单：发照片、发语音，单聊里还有转账、拍一拍（群聊里没有）。 */
@Composable
fun AttachMenu(
    onPhoto: () -> Unit,
    onVoice: () -> Unit,
    onTransfer: () -> Unit,
    onPat: () -> Unit,
    onDismiss: () -> Unit,
    isGroup: Boolean = false
) {
    val actions = buildList {
        add(AppleAction("照片", onClick = onPhoto))
        add(AppleAction("语音", onClick = onVoice))
        if (!isGroup) {
            add(AppleAction("转账", onClick = onTransfer))
            add(AppleAction("拍一拍", onClick = onPat))
        }
        add(AppleAction("取消", AppleAction.Style.Bold, onDismiss))
    }
    AppleDialog(title = "发送", onDismiss = onDismiss, actions = actions)
}
