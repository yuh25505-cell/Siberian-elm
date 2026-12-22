package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.ui.components.ScreenTopBar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SENDERS = listOf("" to "全部", "user" to "我", "assistant" to "对方")

/** 查找当前聊天的记录：关键词、发送人、日期，三个条件可以只填一个。 */
@Composable
internal fun ChatSearchDialog(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    var all by remember { mutableStateOf(emptyList<MessageEntity>()) }
    var keyword by remember { mutableStateOf("") }
    var sender by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    val day = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val time = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    LaunchedEffect(Unit) {
        val cid = AppState.openChatId ?: return@LaunchedEffect
        all = app.db.messageDao().recentDone(cid, 100000).filter { it.type != MessageType.HINT }
    }

    val results = remember(all, keyword, sender, date) {
        if (keyword.isBlank() && sender.isEmpty() && date.isBlank()) emptyList()
        else all.filter {
            (keyword.isBlank() || it.content.contains(keyword.trim(), ignoreCase = true)) &&
                (sender.isEmpty() || it.role == sender) &&
                (date.isBlank() || day.format(Date(it.createdAt)) == date.trim())
        }
    }

    @Composable
    fun field(value: String, hint: String, onChange: (String) -> Unit) = Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface).padding(12.dp)
    ) {
        if (value.isEmpty()) Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth()
        )
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                ScreenTopBar(
                    title = "查找聊天记录",
                    leading = { TextButton(onClick = onClose) { Text("取消", fontSize = 17.sp) } }
                )
                field(keyword, "关键词") { keyword = it }
                field(date, "日期 2026-01-01") { date = it }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(9.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant).padding(2.dp)
                ) {
                    SENDERS.forEach { (key, label) ->
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(7.dp))
                                .background(if (sender == key) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { sender = key }.padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, fontSize = 14.sp, fontWeight = if (sender == key) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(results, key = { it.id }) { m ->
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface).padding(12.dp)
                        ) {
                            Text(
                                "${if (m.role == "user") "我" else "对方"} · ${time.format(Date(m.createdAt))}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                            Text(m.content, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
                        }
                    }
                }
            }
        }
    }
}
