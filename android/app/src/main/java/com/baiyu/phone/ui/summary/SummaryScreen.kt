package com.baiyu.phone.ui.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.components.WebModalButton
import com.baiyu.phone.ui.components.WebModalCard
import com.baiyu.phone.ui.components.isDarkLook
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 对话记忆弹窗：总结卡片（新的在前），可精简、编辑、删除。手动总结按钮在聊天设置里。 */
@Composable
fun SummaryScreen(cid: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: SummaryViewModel = viewModel(key = "summary-$cid") { SummaryViewModel(app, cid) }
    val items by vm.items.collectAsStateWithLifecycle()
    val flow = remember(cid) { app.characters.observe(cid) }
    val character by flow.collectAsStateWithLifecycle(null)

    var editing by remember { mutableStateOf<MessageEntity?>(null) }
    var deleting by remember { mutableStateOf<MessageEntity?>(null) }
    var notice by remember { mutableStateOf<Pair<String, String>?>(null) }
    var askCondenseAll by remember { mutableStateOf(false) }
    val onNotice: (String, String) -> Unit = { t, msg -> notice = t to msg }
    fun ready(): Boolean {
        if (vm.apiReady()) return true
        notice = "还没设置接口" to "请先到设置里填好接口。"
        return false
    }
    val fmt = remember { SimpleDateFormat("yy/M/d HH:mm", Locale.CHINA) }

    WebModalCard(
        title = "“${character?.name.orEmpty()}”的对话记忆",
        heightFraction = 0.8f,
        footer = {
            WebModalButton("全部精简", false, Modifier.weight(1f)) {
                if (items.isNotEmpty() && ready()) askCondenseAll = true
            }
            WebModalButton("关闭", true, Modifier.weight(1f), onClose)
        }
    ) {
        if (items.isEmpty()) {
            Text(
                "还没有生成过任何总结。", fontSize = 15.sp, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(15.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(15.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items.asReversed(), key = { it.id }) { m ->
                    val shape = RoundedCornerShape(8.dp)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(if (isDarkLook()) Color(0xFF3A3A3C) else Color(0xFFF9F9F9), shape)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                            .padding(12.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            listOf<Pair<String, () -> Unit>>(
                                "✨" to { if (ready()) vm.condense(m, onNotice) },
                                "✏️" to { editing = m },
                                "🗑️" to { deleting = m }
                            ).forEach { (icon, run) ->
                                Text(icon, fontSize = 18.sp, modifier = Modifier.clickable(onClick = run).padding(5.dp))
                            }
                        }
                        Text(m.content, fontSize = 14.sp, lineHeight = 22.sp, maxLines = 5, overflow = TextOverflow.Ellipsis)
                        HorizontalDivider(
                            Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Text(
                            "生成于: ${fmt.format(Date(m.createdAt))}",
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (askCondenseAll) {
        AppleDialog(
            title = "确认全部精简",
            message = "确定要精简全部 ${items.size} 条总结吗？此操作会覆盖原始内容且不可恢复。",
            onDismiss = { askCondenseAll = false },
            actions = listOf(
                AppleAction("取消") { askCondenseAll = false },
                AppleAction("精简", AppleAction.Style.Destructive) {
                    askCondenseAll = false
                    vm.condenseAll(items, onNotice)
                }
            )
        )
    }

    if (vm.busyText.isNotEmpty()) AppleProgressDialog(vm.busyText)

    editing?.let { m ->
        AppleInputDialog(
            title = "编辑总结",
            initial = m.content,
            confirmText = "保存",
            multiline = true,
            onConfirm = { vm.edit(m.id, it.trim()); editing = null },
            onDismiss = { editing = null }
        )
    }

    deleting?.let { m ->
        AppleDialog(
            title = "确认删除",
            message = "确定要删除这条总结记忆吗？这可能会影响AI的长期记忆。",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    vm.remove(m)
                    deleting = null
                }
            )
        )
    }

    notice?.let { (t, msg) ->
        AppleDialog(
            title = t,
            message = msg,
            onDismiss = { notice = null },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null })
        )
    }
}
