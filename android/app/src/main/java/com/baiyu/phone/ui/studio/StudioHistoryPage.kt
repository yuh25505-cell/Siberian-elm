package com.baiyu.phone.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.studio.StudioRecord
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleDialogFrame
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 故事记录：演完生成过小说的都在这里，点开读，长按删除。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StudioHistoryPage(records: List<StudioRecord>, onDelete: (String) -> Unit, onBack: () -> Unit) {
    var reading by remember { mutableStateOf<StudioRecord?>(null) }
    var deleting by remember { mutableStateOf<StudioRecord?>(null) }
    val fmt = remember { SimpleDateFormat("yyyy/M/d HH:mm", Locale.getDefault()) }
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        StudioHeader("故事记录", left = "‹", onLeft = onBack)
        if (records.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(top = 60.dp), contentAlignment = Alignment.TopCenter) {
                Text("还没有完成过任何故事哦。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(records, key = { it.id }) { r ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface)
                            .combinedClickable(onClick = { reading = r }, onLongClick = { deleting = r })
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(r.scriptName, color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("🎭 参与者: ${r.role1}, ${r.role2}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(fmt.format(Date(r.timestamp)), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    }
                }
            }
        }
    }
    reading?.let { StudioNovelDialog(it.novel, onClose = { reading = null }) }
    deleting?.let { r ->
        AppleDialog(
            title = "删除记录",
            message = "确定要删除这条故事记录吗？此操作不可撤销。",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    onDelete(r.id)
                    deleting = null
                },
            ),
            onDismiss = { deleting = null },
        )
    }
}

/** 读小说的居中弹窗，内容很长时在里面滚动。 */
@Composable
internal fun StudioNovelDialog(text: String, onClose: () -> Unit) {
    AppleDialogFrame(onDismiss = onClose, actions = listOf(AppleAction("关闭", AppleAction.Style.Bold, onClose))) {
        Text("故事", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(
            text,
            fontSize = 15.sp,
            lineHeight = 24.sp,
            modifier = Modifier.padding(top = 10.dp).heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
        )
    }
}
