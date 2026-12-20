package com.baiyu.phone.ui.chat

import androidx.compose.runtime.Composable
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

/** 输入框左边“＋”点开的菜单：发照片、发语音，单聊里还有转账、拍一拍，群聊里有红包、投票（群聊没有转账和拍一拍）。 */
@Composable
fun AttachMenu(
    onPhoto: () -> Unit,
    onVoice: () -> Unit,
    onTransfer: () -> Unit,
    onPat: () -> Unit,
    onDismiss: () -> Unit,
    isGroup: Boolean = false,
    onRedPacket: () -> Unit = {},
    onPoll: () -> Unit = {}
) {
    val actions = buildList {
        add(AppleAction("照片", onClick = onPhoto))
        add(AppleAction("语音", onClick = onVoice))
        if (isGroup) {
            add(AppleAction("红包", onClick = onRedPacket))
            add(AppleAction("投票", onClick = onPoll))
        } else {
            add(AppleAction("转账", onClick = onTransfer))
            add(AppleAction("拍一拍", onClick = onPat))
        }
        add(AppleAction("取消", AppleAction.Style.Bold, onDismiss))
    }
    AppleDialog(title = "发送", onDismiss = onDismiss, actions = actions)
}
