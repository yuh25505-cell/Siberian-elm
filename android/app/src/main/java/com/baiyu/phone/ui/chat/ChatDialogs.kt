package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.favorite.FavoriteStore
import com.baiyu.phone.domain.NaiDraw
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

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
    var drawing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    if (drawing) {
        AppleProgressDialog("正在重绘")
        return
    }
    failed?.let { text ->
        AppleDialog(
            title = "重绘失败",
            message = text,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold, onDismiss)),
            onDismiss = onDismiss
        )
        return
    }
    if (editing) {
        MessageEditorDialog(m, onDone = onDismiss)
        return
    }
    val normal = m.status == MessageStatus.DONE &&
        m.type in setOf(MessageType.TEXT, MessageType.VOICE, MessageType.IMAGE, MessageType.STICKER)
    val actions = buildList<Pair<String, () -> Unit>> {
        if (normal) {
            add("编辑消息" to { editing = true })
            add("复制文本" to onCopy)
            add("撤回" to onRecall)
            add("引用" to onQuote)
            if (m.type == MessageType.TEXT || m.type == MessageType.VOICE) {
                add("收藏" to { favorite(app, m); onDismiss() })
            }
        } else if (m.type == MessageType.NAI_IMAGE && m.status == MessageStatus.DONE) {
            add("🎨 重绘图片" to {
                drawing = true
                scope.launch {
                    try {
                        val cid = m.characterId
                        app.db.messageDao().setExtra(m.id, NaiDraw(app).image(cid, m.content))
                        onDismiss()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        failed = e.message ?: "网络出错"
                        drawing = false
                    }
                }
                Unit
            })
            add("撤回" to onRecall)
        } else if (m.type == MessageType.TRANSFER && m.status == MessageStatus.DONE) {
            add("编辑消息" to { editing = true })
        } else if (m.status == MessageStatus.ERROR) {
            add("复制文本" to onCopy)
        }
        add("进入多选" to onSelect)
    }
    ActionCard(actions, onDismiss)
}

/** 网页版的消息菜单：居中窄卡片，没有标题，最下面是灰底“取消”。 */
@Composable
private fun ActionCard(actions: List<Pair<String, () -> Unit>>, onDismiss: () -> Unit) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .width(250.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (dark) Color(0xFF2C2C2E) else Color.White)
        ) {
            actions.forEachIndexed { index, (label, click) ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ActionRow(label, Modifier.clickable(onClick = click))
            }
            ActionRow(
                "取消",
                Modifier
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (dark) Color(0xFF3A3A3C) else Color(0xFFF0F0F0))
                    .clickable(onClick = onDismiss)
            )
        }
    }
}

@Composable
private fun ActionRow(label: String, modifier: Modifier) {
    Text(
        label,
        modifier = modifier.fillMaxWidth().padding(12.dp),
        color = MaterialTheme.colorScheme.primary,
        fontSize = 17.sp,
        textAlign = TextAlign.Center
    )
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

/** 多选模式的顶部条：取消 / 已选几条 / 收藏 / 分享 / 删除。 */
@Composable
fun SelectionBar(count: Int, onShare: () -> Unit, onDelete: () -> Unit, onCancel: () -> Unit) {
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
        TextButton(onClick = {
            // 借分享的流程拿到选中的消息，然后退出多选
            FavoriteSelection.pending = true
            onShare()
            onCancel()
        }) { Text("收藏", fontSize = 17.sp) }
        TextButton(onClick = { FavoriteSelection.pending = false; onShare() }) { Text("分享", fontSize = 17.sp) }
        TextButton(onClick = onDelete) {
            Text("删除", fontSize = 17.sp, color = MaterialTheme.colorScheme.error)
        }
    }
}
