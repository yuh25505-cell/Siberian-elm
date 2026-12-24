package com.baiyu.phone.ui.chat

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.favorite.FavoriteStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 长按消息弹出的菜单：编辑消息、复制文本、撤回、引用、收藏、进入多选。 */
@Composable
fun MessageMenu(
    m: MessageEntity,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onRecall: () -> Unit,
    onQuote: () -> Unit,
    onSelect: () -> Unit
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    var editing by remember { mutableStateOf(false) }
    if (editing) {
        MessageEditorDialog(m, onDone = onDismiss)
        return
    }
    val normal = m.status == MessageStatus.DONE &&
        m.type in setOf(MessageType.TEXT, MessageType.VOICE, MessageType.IMAGE, MessageType.STICKER)
    val actions = buildList {
        if (normal) {
            add(AppleAction("编辑消息") { editing = true })
            add(AppleAction("复制文本", onClick = onCopy))
            add(AppleAction("撤回", onClick = onRecall))
            add(AppleAction("引用", onClick = onQuote))
            if (m.type == MessageType.TEXT || m.type == MessageType.VOICE) {
                add(AppleAction("收藏") { favorite(app, m); onDismiss() })
            }
        } else if (m.status == MessageStatus.ERROR) {
            add(AppleAction("复制文本", onClick = onCopy))
        }
        add(AppleAction("进入多选", onClick = onSelect))
        add(AppleAction("取消", AppleAction.Style.Bold, onDismiss))
    }
    AppleDialog(title = "消息", actions = actions, onDismiss = onDismiss)
}

private fun favorite(app: BaiyuApp, m: MessageEntity) {
    CoroutineScope(Dispatchers.IO).launch {
        val author = if (m.role == "user") "我" else {
            val id = m.sender.ifEmpty { m.characterId }
            app.db.characterDao().list().firstOrNull { it.id == id }?.name.orEmpty()
        }
        FavoriteStore.get(app).add("来自聊天", author, m.content)
    }
}

/** 多选模式的顶部条：取消 / 已选几条 / 删除。 */
@Composable
fun SelectionBar(count: Int, onDelete: () -> Unit, onCancel: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onCancel) { Text("取消", fontSize = 17.sp) }
        Text(
            text = "已选 $count 条",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onDelete) {
            Text("删除", fontSize = 17.sp, color = MaterialTheme.colorScheme.error)
        }
    }
}
