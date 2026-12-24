package com.baiyu.phone.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.baiyu.phone.data.settings.SoundStore
import com.baiyu.phone.service.Sounds
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog

/** 改来电铃声、消息提示音的网址。 */
@Composable
fun SoundDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember { SoundStore.get(context) }
    var editing by remember { mutableStateOf<String?>(null) }

    when (editing) {
        "ringtone" -> AppleInputDialog(
            title = "来电铃声网址",
            initial = store.ringtone,
            confirmText = "保存",
            onConfirm = { store.ringtone = it; editing = null },
            onDismiss = { editing = null }
        )
        "message" -> AppleInputDialog(
            title = "提示音网址",
            initial = store.message,
            confirmText = "保存",
            onConfirm = { store.message = it; editing = null },
            onDismiss = { editing = null }
        )
        else -> AppleDialog(
            title = "铃声和提示音",
            onDismiss = onDismiss,
            actions = listOf(
                AppleAction("来电铃声") { editing = "ringtone" },
                AppleAction("消息提示音") { editing = "message" },
                AppleAction("试听提示音") { Sounds.message(context) },
                AppleAction("恢复默认", AppleAction.Style.Destructive) {
                    store.restore(null)
                    onDismiss()
                },
                AppleAction("取消", AppleAction.Style.Bold, onDismiss)
            )
        )
    }
}
