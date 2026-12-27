package com.baiyu.phone.ui.memory

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.memory.Memory
import com.baiyu.phone.data.memory.MemoryStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.WebPageHeader
import com.baiyu.phone.ui.components.isNightLook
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
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var adding by remember { mutableStateOf(false) }
    var warning by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<Memory?>(null) }
    val colors = MaterialTheme.colorScheme
    val night = isNightLook()

    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }

    // 未到期的约定排最前，越近越靠前
    val (active, past) = all.partition { it.target > now }
    val shown = active.sortedBy { it.target } + past

    Column(Modifier.fillMaxSize().background(colors.background)) {
        WebPageHeader("我们的回忆", { back?.onBackPressed() }) {
            Text("+", fontSize = 24.sp, color = colors.primary, modifier = Modifier.clickable { adding = true }.padding(horizontal = 10.dp))
        }
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Text("这里还没有共同的回忆和约定呢~", color = colors.onSurfaceVariant, modifier = Modifier.padding(vertical = 65.dp))
            }
        } else LazyColumn(
            Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(15.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            items(shown, key = { it.id }) { m ->
                val shape = RoundedCornerShape(12.dp)
                if (m.target > now) {
                    val s = (m.target - now) / 1000
                    Box(
                        Modifier.fillMaxWidth().shadow(6.dp, shape).clip(shape)
                            .background(Brush.linearGradient(listOf(Color(0xFF667EEA), Color(0xFF764BA2))))
                            .combinedClickable(onClick = {}, onLongClick = { deleting = m })
                    ) {
                        Text("✨", fontSize = 50.sp, color = Color.White.copy(alpha = 0.1f))
                        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(m.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color.White, textAlign = TextAlign.Center)
                            Text(
                                "${s / 86400}天 ${s / 3600 % 24}时 ${s / 60 % 60}分 ${s % 60}秒",
                                fontSize = 28.sp,
                                lineHeight = 36.sp,
                                letterSpacing = 2.sp,
                                fontWeight = FontWeight.Light,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 15.dp)
                            )
                            HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                            Text(
                                "目标时间: ${full.format(m.target)}",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }
                    }
                } else {
                    val head = when {
                        m.target > 0 -> "[约定达成] ${m.text}"
                        m.author.isNotBlank() -> "${m.author} 的日记"
                        else -> "我们的回忆"
                    }
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min).shadow(2.dp, shape).clip(shape)
                            .background(if (night) Color(0xFF2A2418) else Color(0xFFFFFAF0))
                            .combinedClickable(onClick = {}, onLongClick = { deleting = m })
                    ) {
                        Box(Modifier.width(5.dp).fillMaxHeight().background(Color(0xFFFFB74D)))
                        Column(Modifier.weight(1f).padding(15.dp)) {
                            Text(format.format(m.time), fontSize = 11.sp, color = Color(0xFFA1887F))
                            Text(
                                head,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFD98100),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                            )
                            HorizontalDivider(color = Color(0x26D98100))
                            Text(
                                if (m.target > 0) "在 ${format.format(m.target)}，我们一起见证了这个约定。" else m.text,
                                fontSize = 14.sp,
                                lineHeight = 24.sp,
                                color = if (night) Color(0xFFD7CCC8) else Color(0xFF5D4037),
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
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
