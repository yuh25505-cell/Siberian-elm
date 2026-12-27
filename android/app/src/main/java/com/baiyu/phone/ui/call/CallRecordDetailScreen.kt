package com.baiyu.phone.ui.call

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.domain.call.CallCodec
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

/** 通话详情弹窗（网页版样子）：标题、文字稿、底部“删除记录”和“关闭”。 */
@Composable
fun CallRecordDetailScreen(id: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: CallRecordsViewModel = viewModel { CallRecordsViewModel(app) }
    val record by remember(id) { vm.record(id) }.collectAsStateWithLifecycle(null)
    var confirm by remember { mutableStateOf(false) }
    var deleted by remember { mutableStateOf(false) }

    if (deleted) {
        AppleDialog(
            title = "通话记录已删除。",
            onDismiss = onClose,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold, onClick = onClose))
        )
        return
    }
    val r = record ?: return
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val lines = remember(r.transcript) { CallCodec.decodeLines(r.transcript) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxWidth(0.9f)
                .fillMaxHeight(0.7f)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Text(
                "通话于 ${callDateText(r.startedAt)} (时长: ${CallCodec.durationText(r.duration)})",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(14.dp)
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .background(if (dark) Color(0xFF111111) else Color(0xFFF0F2F5)),
                contentPadding = PaddingValues(15.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (lines.isEmpty()) {
                    item {
                        Text(
                            "这次通话没有留下文字记录。", fontSize = 15.sp, color = Color(0xFF8A8A8A),
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                items(lines) { line ->
                    val mine = line.role == "user"
                    val bg = when {
                        mine -> if (dark) Color(0xFF2F5A2A) else Color(0xFFDCF8C6)
                        else -> if (dark) Color(0xFF2C2C2E) else Color.White
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                        Text(
                            line.content,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .widthIn(max = 260.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bg)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FooterButton("删除记录", Color(0xFFFF3B30), Modifier.weight(1f)) { confirm = true }
                FooterButton("关闭", MaterialTheme.colorScheme.primary, Modifier.weight(1f), onClose)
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

@Composable
private fun FooterButton(label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(10.dp)).background(color).clickable(onClick = onClick).padding(vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}
