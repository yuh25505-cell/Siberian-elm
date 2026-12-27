package com.baiyu.phone.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.ui.components.WebAlert
import com.baiyu.phone.ui.components.WebField
import com.baiyu.phone.ui.components.WebModal
import com.baiyu.phone.ui.components.WebModalButton

/** 群公告：大家都能看；群主和管理员多一个“编辑”按钮，点了换成输入框，保存后聊天里多一条“修改了群公告”的提示。 */
@Composable
fun AnnouncementDialog(
    text: String,
    canEdit: Boolean,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(text) }
    var saved by remember { mutableStateOf(false) }
    if (saved) {
        WebAlert("群公告已更新！", onDismiss)
        return
    }
    WebModal(
        title = "群公告",
        onDismiss = onDismiss,
        dismissOnOutside = !editing,
        footer = {
            if (editing) {
                WebModalButton("取消", false, Modifier.weight(1f)) { editing = false }
                WebModalButton("保存", true, Modifier.weight(1f)) {
                    onSave(draft.trim())
                    saved = true
                }
            } else {
                if (canEdit) {
                    WebModalButton("编辑", false, Modifier.weight(1f)) {
                        draft = text
                        editing = true
                    }
                }
                WebModalButton("关闭", true, Modifier.weight(1f), onDismiss)
            }
        }
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(15.dp)) {
            if (editing) {
                WebField(draft, { draft = it }, "", lines = 6)
            } else {
                Text(text.ifBlank { "暂无公告" }, fontSize = 16.sp, lineHeight = 24.sp)
            }
        }
    }
}
