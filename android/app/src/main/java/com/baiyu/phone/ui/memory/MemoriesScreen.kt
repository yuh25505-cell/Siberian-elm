package com.baiyu.phone.ui.memory

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.memory.Memory
import com.baiyu.phone.data.memory.MemoryStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MemoriesScreen() {
    val context = LocalContext.current
    val store = remember { MemoryStore.get(context) }
    val all by store.items.collectAsState()
    val format = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).apply { isLenient = false } }
    val full = remember { SimpleDateFormat("yyyy年M月d日EEEE HH:mm", Locale.CHINA) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var adding by remember { mutableStateOf(false) }
    var warning by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<Memory?>(null) }
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }

    // 未到期的约定排最前，越近越靠前
    val (active, past) = all.partition { it.target > now }
    val shown = active.sortedBy { it.target } + past

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("回忆", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, modifier = Modifier.weight(1f))
            Text("+", fontSize = 30.sp, color = Color(0xFF007AFF), modifier = Modifier.clickable { adding = true }.padding(horizontal = 10.dp))
        }
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("这里还没有共同的回忆和约定呢~", color = colors.onSurfaceVariant)
            }
        } else LazyColumn(contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(shown, key = { it.id }) { m ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surface)
                        .combinedClickable(onClick = {}, onLongClick = { deleting = m }).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (m.target > now) {
                        val s = (m.target - now) / 1000
                        Text(m.text, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        Text("${s / 86400}天 ${s / 3600 % 24}时 ${s / 60 % 60}分 ${s % 60}秒", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                        Text("目标时间: ${full.format(m.target)}", fontSize = 12.sp, color = colors.onSurfaceVariant)
                    } else {
                        val head = when {
                            m.target > 0 -> "[约定达成] ${m.text}"
                            m.author.isNotBlank() -> "${m.author} 的日记"
                            else -> "我们的回忆"
                        }
                        Text(format.format(m.time), fontSize = 12.sp, color = colors.onSurfaceVariant)
                        Text(head, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        Text(
                            if (m.target > 0) "在 ${format.format(m.target)}，我们一起见证了这个约定。" else m.text,
                            color = colors.onSurface
                        )
                    }
                }
            }
        }
    }

    if (adding) CountdownDialog(
        onSave = { title, date, time ->
            if (title.isEmpty() || date.isEmpty() || time.isEmpty()) {
                warning = "请填写完整的约定标题和日期！"
            } else {
                val at = runCatching { format.parse("$date $time")?.time }.getOrNull()
                if (at == null || at <= System.currentTimeMillis()) {
                    warning = "请输入一个有效的、未来的日期！"
                } else {
                    // 作者留空代表“我”建的，所有角色都能看到
                    store.add(title, target = at)
                    adding = false
                }
            }
        },
        onDismiss = { adding = false }
    )

    warning?.let { text ->
        AppleDialog(
            title = "提示",
            message = text,
            onDismiss = { warning = null },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { warning = null })
        )
    }

    deleting?.let { m ->
        val countdown = m.target > now
        AppleDialog(
            title = if (countdown) "删除约定" else "删除记录",
            message = if (countdown) "确定要删除这个约定吗？" else "确定要删除这条记录吗？",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) { store.remove(m.id); deleting = null }
            )
        )
    }
}
