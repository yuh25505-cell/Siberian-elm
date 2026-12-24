package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.ui.components.ScreenTopBar
import com.baiyu.phone.ui.components.roleTags
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val ME = "me"
private const val OTHER = "other"

private fun highlight(text: String, key: String, color: Color) = buildAnnotatedString {
    append(text)
    if (key.isNotEmpty()) {
        var i = text.indexOf(key, 0, ignoreCase = true)
        while (i >= 0) {
            addStyle(SpanStyle(background = color), i, i + key.length)
            i = text.indexOf(key, i + key.length, ignoreCase = true)
        }
    }
}

/** 查找当前聊天的记录：关键词、发送人、日期，三个条件可以只填一个。点结果跳到那条消息。 */
@Composable
internal fun ChatSearchDialog(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val cid = remember { AppState.openChatId } ?: return
    val vm: ChatViewModel = viewModel(key = "chat-$cid") { ChatViewModel(app, cid) }
    val isGroup by vm.isGroup.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val meta by vm.groupMeta.collectAsStateWithLifecycle()
    val myName by vm.myName.collectAsStateWithLifecycle()
    var all by remember { mutableStateOf(emptyList<MessageEntity>()) }
    var keyword by remember { mutableStateOf("") }
    var sender by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var pickingDate by remember { mutableStateOf(false) }
    val day = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val time = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(Unit) {
        all = app.db.messageDao().recentDone(cid, 100000).filter {
            it.type != MessageType.HINT && it.type != MessageType.RECALLED && it.type != MessageType.SYSTEM
        }
    }

    val empty = keyword.isBlank() && sender.isEmpty() && date.isEmpty()
    val results = remember(all, keyword, sender, date) {
        if (keyword.isBlank() && sender.isEmpty() && date.isEmpty()) emptyList()
        else all.filter {
            (keyword.isBlank() || it.content.contains(keyword.trim(), ignoreCase = true)) &&
                when (sender) {
                    "" -> true
                    ME -> it.role == "user"
                    OTHER -> it.role == "assistant"
                    else -> it.role == "assistant" && it.sender == sender
                } &&
                (date.isEmpty() || day.format(Date(it.createdAt)) == date)
        }.take(100)
    }

    val senders = buildList {
        add("" to "所有人")
        add(ME to myName)
        if (isGroup) members.values.forEach { add(it.id to meta.nick(it.id, it.name)) }
        else add(OTHER to vm.characterName())
    }

    val boxModifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
        .clip(RoundedCornerShape(10.dp)).background(colors.surface)

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = colors.background) {
            Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                ScreenTopBar(
                    title = "查找聊天记录",
                    leading = { TextButton(onClick = onClose) { Text("取消", fontSize = 17.sp) } }
                )
                Box(boxModifier.padding(12.dp)) {
                    if (keyword.isEmpty()) Text("关键词", color = colors.onSurfaceVariant, fontSize = 16.sp)
                    BasicTextField(
                        value = keyword,
                        onValueChange = { keyword = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.onSurface, fontSize = 16.sp),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Box(boxModifier.clickable { pickingDate = true }.padding(12.dp)) {
                    Text(
                        date.ifEmpty { "日期" },
                        color = if (date.isEmpty()) colors.onSurfaceVariant else colors.onSurface,
                        fontSize = 16.sp
                    )
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    senders.forEach { (key, label) ->
                        Text(
                            label,
                            fontSize = 14.sp,
                            color = if (sender == key) colors.onPrimary else colors.onSurface,
                            fontWeight = if (sender == key) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.clip(RoundedCornerShape(50))
                                .background(if (sender == key) colors.primary else colors.surface)
                                .clickable { sender = key }.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
                if (results.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(if (empty) "输入条件开始搜索" else "未找到相关记录", color = colors.onSurfaceVariant)
                    }
                } else LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(results, key = { it.id }) { m ->
                        val speaker = if (isGroup && m.role == "assistant") {
                            members[m.sender]?.let {
                                Speaker(meta.nick(it.id, it.name), it.avatarPath, roleTags(meta, it.id), it.id)
                            } ?: Speaker("成员", "")
                        } else {
                            null
                        }
                        val name = when {
                            m.role == "user" -> myName
                            isGroup -> members[m.sender]?.let { meta.nick(it.id, it.name) } ?: "成员"
                            else -> vm.characterName()
                        }
                        val content = when (m.type) {
                            MessageType.STICKER -> "[表情]"
                            MessageType.IMAGE, MessageType.NAI_IMAGE -> "[图片]"
                            else -> m.content
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp)).background(colors.surface)
                                .clickable { ChatJump.target.value = m; onClose() }.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BubbleAvatar(m, speaker, myName)
                            Column(Modifier.weight(1f)) {
                                Row {
                                    Text(name, color = colors.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                    Text(time.format(Date(m.createdAt)), color = colors.onSurfaceVariant, fontSize = 13.sp)
                                }
                                Text(
                                    highlight(content, keyword.trim(), colors.primary.copy(alpha = 0.25f)),
                                    color = colors.onSurface, fontSize = 16.sp,
                                    maxLines = 3, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (pickingDate) {
        ChatDatePicker(
            selected = date,
            onPick = { date = it; pickingDate = false },
            onDismiss = { pickingDate = false }
        )
    }
}
