package com.baiyu.phone.ui.tukey

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.tukey.TUKEY_DEFAULT_ICON
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog

/**
 * 添加一个带图标的自定义项（收支分类或账户类型）：先输入名称，再选图标来源（本地上传/网络URL/默认图标）。
 */
@Composable
internal fun AddIconFlow(title: String, onDone: (String, String) -> Unit, onCancel: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) {
            onCancel()
        } else {
            val path = app.avatars.saveFromUri(uri)
            if (path != null) onDone(name, path) else message = "图标无效，添加取消。"
        }
    }

    when (step) {
        0 -> AppleInputDialog(
            title = title,
            initial = "",
            confirmText = "下一步",
            onConfirm = {
                name = it.trim()
                step = 1
            },
            onDismiss = onCancel
        )
        1 -> AppleDialog(
            title = "选择图标",
            actions = listOf(
                AppleAction("从本地上传") {
                    step = 3
                    picker.launch("image/*")
                },
                AppleAction("使用网络URL") { step = 2 },
                AppleAction("使用默认图标") { onDone(name, TUKEY_DEFAULT_ICON) },
                AppleAction("取消", onClick = onCancel)
            ),
            onDismiss = onCancel
        )
        2 -> AppleInputDialog(
            title = "图标URL",
            initial = "",
            confirmText = "确定",
            onConfirm = { onDone(name, it.trim()) },
            onDismiss = onCancel
        )
    }

    message?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold, onCancel)),
            onDismiss = onCancel
        )
    }
}
