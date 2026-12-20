package com.baiyu.phone.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog

/** 群公告：大家都能看；群主和管理员多一个“编辑”按钮，点了换成输入框，保存后聊天里多一条“修改了群公告”的提示。 */
@Composable
fun AnnouncementDialog(
    text: String,
    canEdit: Boolean,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var editing by remember { mutableStateOf(false) }
    if (editing) {
        AppleInputDialog(
            title = "编辑群公告",
            initial = text,
            confirmText = "保存",
            multiline = true,
            onConfirm = { onSave(it.trim()); onDismiss() },
            onDismiss = { editing = false }
        )
    } else {
        val close = AppleAction("关闭", AppleAction.Style.Bold) { onDismiss() }
        AppleDialog(
            title = "群公告",
            message = text.ifBlank { "暂无公告" },
            onDismiss = onDismiss,
            actions = if (canEdit) listOf(AppleAction("编辑") { editing = true }, close) else listOf(close)
        )
    }
}
