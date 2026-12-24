package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.room.withTransaction
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.settings.Checkpoint
import com.baiyu.phone.data.settings.CheckpointStore
import com.baiyu.phone.domain.reply.BubblePreview
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.ScreenTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 时间轴管理：新存档、读取、删除、重开新剧情。 */
@Composable
internal fun TimelinePage(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val cid = remember { AppState.openChatId } ?: return
    val store = remember { CheckpointStore.get(app) }
    val scope = rememberCoroutineScope()
    val busy by remember { app.repository.isBusy(cid) }.collectAsState(false)
    var saves by remember { mutableStateOf(emptyList<Checkpoint>()) }
    var naming by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf<Checkpoint?>(null) }
    var deleting by remember { mutableStateOf<Checkpoint?>(null) }
    var restarting by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    val date = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }
    val colors = MaterialTheme.colorScheme

    suspend fun reload() {
        saves = withContext(Dispatchers.IO) { store.list(cid) }
    }

    /** 把当前聊天整个换成 next（总结记忆不动）。 */
    suspend fun replaceChat(next: Checkpoint?) {
        val dao = app.db.messageDao()
        app.db.withTransaction {
            dao.recentAll(cid, Int.MAX_VALUE).map { it.id }.chunked(500).forEach { dao.deleteMany(it) }
            next?.messages?.chunked(500)?.forEach { dao.saveAll(it) }
        }
        app.repository.delete(cid, emptyList())
    }

    val guard: (() -> Unit) -> Unit = { action ->
        if (busy) done = "对方正在回复，请稍后再试。" to false else action()
    }

    LaunchedEffect(Unit) { reload() }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = colors.background) {
            Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                ScreenTopBar(
                    title = "时间轴管理",
                    leading = { TextButton(onClick = onClose) { Text("关闭", fontSize = 17.sp) } },
                    trailing = {
                        TextButton(onClick = {
                            guard {
                                naming = "存档于 " + SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                            }
                        }) { Text("新存档", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                    }
                )
                Box(
                    Modifier.fillMaxWidth().padding(16.dp)
                        .clip(RoundedCornerShape(12.dp)).background(colors.surface)
                        .clickable { guard { restarting = true } }.padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("重开新剧情", fontSize = 17.sp, color = colors.error)
                }
                if (saves.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("暂无存档记录", color = colors.onSurfaceVariant)
                    }
                } else LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(saves, key = { it.id }) { cp ->
                        val shown = cp.messages.filter {
                            it.type != MessageType.INNER_VOICE && it.type != MessageType.HINT
                        }
                        val preview = shown.lastOrNull()
                            ?.let { BubblePreview.of(it.type, it.content).take(20) } ?: "无记录"
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)
                                .clip(RoundedCornerShape(12.dp)).background(colors.surface).padding(14.dp)
                        ) {
                            Text(cp.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                            Text(
                                "${date.format(Date(cp.time))} · ${shown.size}条记录",
                                fontSize = 13.sp, color = colors.onSurfaceVariant
                            )
                            Text(
                                preview, fontSize = 14.sp, color = colors.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { guard { loading = cp } }) { Text("读取") }
                                TextButton(onClick = { deleting = cp }) { Text("删除", color = colors.error) }
                            }
                        }
                    }
                }
            }
        }
    }

    naming?.let { initial ->
        AppleInputDialog(
            title = "新建存档",
            initial = initial,
            confirmText = "保存",
            onConfirm = { name ->
                naming = null
                scope.launch {
                    val now = app.db.messageDao().recentAll(cid, Int.MAX_VALUE).reversed()
                    withContext(Dispatchers.IO) { store.add(cid, name.trim(), now) }
                    reload()
                    done = "存档成功！(包含心声)" to false
                }
            },
            onDismiss = { naming = null }
        )
    }

    loading?.let { cp ->
        AppleDialog(
            title = "确认读取",
            message = "确定要读取存档“${cp.name}”吗？读取后，当前的未保存进度将会丢失！",
            onDismiss = { loading = null },
            actions = listOf(
                AppleAction("取消") { loading = null },
                AppleAction("读取", AppleAction.Style.Destructive) {
                    loading = null
                    scope.launch {
                        replaceChat(cp)
                        done = "已回溯至：${cp.name}" to true
                    }
                }
            )
        )
    }

    deleting?.let { cp ->
        AppleDialog(
            title = "删除存档",
            message = "确定要删除这个存档吗？不可恢复。",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    deleting = null
                    scope.launch {
                        withContext(Dispatchers.IO) { store.remove(cid, cp.id) }
                        reload()
                    }
                }
            )
        )
    }

    if (restarting) {
        AppleDialog(
            title = "重开新剧情",
            message = "确定要清空当前所有聊天记录和心声，开始一条新的故事线吗？建议先保存当前进度为存档！",
            onDismiss = { restarting = false },
            actions = listOf(
                AppleAction("取消") { restarting = false },
                AppleAction("重开", AppleAction.Style.Destructive) {
                    restarting = false
                    scope.launch {
                        replaceChat(null)
                        done = "已重置，新的故事开始了。" to true
                    }
                }
            )
        )
    }

    done?.let { (text, close) ->
        val ok = {
            done = null
            if (close) onClose()
        }
        AppleDialog(
            title = "提示",
            message = text,
            onDismiss = ok,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { ok() })
        )
    }
}
