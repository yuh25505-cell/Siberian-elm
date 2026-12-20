package com.baiyu.phone.ui.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.ScreenTopBar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 对话记忆页：总结卡片列表（新的在前），每张可编辑、删除，底部是“立即手动总结”。 */
@Composable
fun SummaryScreen(cid: String) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: SummaryViewModel = viewModel(key = "summary-$cid") { SummaryViewModel(app, cid) }
    val items by vm.items.collectAsStateWithLifecycle()

    var editing by remember { mutableStateOf<MessageEntity?>(null) }
    var deleting by remember { mutableStateOf<MessageEntity?>(null) }
    var notice by remember { mutableStateOf<Pair<String, String>?>(null) }
    val fmt = remember { SimpleDateFormat("yy/M/d HH:mm", Locale.CHINA) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        ScreenTopBar(title = "对话记忆")
        if (items.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("还没有生成过任何总结。", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items.asReversed(), key = { it.id }) { m ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(14.dp)
                    ) {
                        Text(m.content, fontSize = 16.sp, lineHeight = 22.sp)
                        Row(
                            Modifier.fillMaxWidth().padding(top = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                fmt.format(Date(m.createdAt)),
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row {
                                Text(
                                    "编辑",
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { editing = m }.padding(8.dp)
                                )
                                Text(
                                    "删除",
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.clickable { deleting = m }.padding(8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.navigationBarsPadding()) {
            GroupedList {
                GroupedActionRow(if (vm.running) "正在总结…" else "立即手动总结") {
                    when {
                        vm.running -> Unit
                        !vm.apiReady() -> notice = "还没设置接口" to "请先到设置里填好接口。"
                        else -> vm.summarizeNow { t, msg -> notice = t to msg }
                    }
                }
            }
        }
    }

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
