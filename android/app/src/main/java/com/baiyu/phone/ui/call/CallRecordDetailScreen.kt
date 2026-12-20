package com.baiyu.phone.ui.call

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.domain.call.CallCodec
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.ScreenTopBar

/** 一次通话的完整文字稿：我说的靠右，对方说的靠左，最底下可以删除这条记录。 */
@Composable
fun CallRecordDetailScreen(id: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: CallRecordsViewModel = viewModel { CallRecordsViewModel(app) }
    val record by remember(id) { vm.record(id) }.collectAsStateWithLifecycle(null)
    var confirm by remember { mutableStateOf(false) }
    var deleted by remember { mutableStateOf(false) }

    LaunchedEffect(deleted) { if (deleted) onClose() }

    val r = record
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()
    ) {
        ScreenTopBar(title = if (r == null) "通话记录" else "通话于 ${callDateText(r.startedAt)}")
        if (r != null) {
            val lines = remember(r.transcript) { CallCodec.decodeLines(r.transcript) }
            Text(
                "时长：${CallCodec.durationText(r.duration)}",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (lines.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("这次通话没有留下文字记录。", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(lines) { line ->
                        val mine = line.role == "user"
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                        ) {
                            Text(
                                text = line.content,
                                fontSize = 16.sp,
                                color = if (mine) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .widthIn(max = 280.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (mine) Color(0xFF007AFF) else MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
            Box(
                Modifier
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                GroupedActionRow("删除这条记录", destructive = true) { confirm = true }
            }
        }
    }

    if (confirm) {
        AppleDialog(
            title = "确认删除",
            message = "确定要永久删除这条通话记录吗？此操作不可恢复。",
            onDismiss = { confirm = false },
            actions = listOf(
                AppleAction("取消", onClick = { confirm = false }),
                AppleAction("删除", AppleAction.Style.Destructive) { confirm = false; vm.delete(id); deleted = true }
            )
        )
    }
}
