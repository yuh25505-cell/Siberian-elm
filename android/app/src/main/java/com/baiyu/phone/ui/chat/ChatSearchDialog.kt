package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextAlign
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
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.FramedAvatar
import com.baiyu.phone.ui.components.WebPageHeader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val ME = "me"
private const val OTHER = "other"

private fun highlight(text: String, key: String) = buildAnnotatedString {
    append(text)
    if (key.isNotEmpty()) {
        var i = text.indexOf(key, 0, ignoreCase = true)
        while (i >= 0) {
            addStyle(
                SpanStyle(background = Color(0xFFFFDE5C), color = Color(0xFF5D4037), fontWeight = FontWeight.Bold),
                i, i + key.length
            )
            i = text.indexOf(key, i + key.length, ignoreCase = true)
        }
    }
}

/** 查找当前聊天的记录，页面和网页版一样：关键词、人物、日期，点“开始查找”出结果，点结果跳到那条消息。 */
@Composable
internal fun ChatSearchDialog(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val cid = remember { AppState.openChatId } ?: return
    val vm: ChatViewModel = viewModel(key = "chat-$cid") { ChatViewModel(app, cid) }
    val isGroup by vm.isGroup.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val meta by vm.groupMeta.collectAsStateWithLifecycle()
    val myName by vm.myName.collectAsStateWithLifecycle()
    val looks by LookStore.get(app).value.collectAsStateWithLifecycle()
    val characterFlow = remember(cid) { app.db.characterDao().observe(cid) }
    val character by characterFlow.collectAsStateWithLifecycle(initialValue = null)
    var all by remember { mutableStateOf(emptyList<MessageEntity>()) }
    var keyword by remember { mutableStateOf("") }
    var sender by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var pickingDate by remember { mutableStateOf(false) }
    var pickingSender by remember { mutableStateOf(false) }
    var needInput by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<MessageEntity>?>(null) }
    var searched by remember { mutableStateOf("") }
    val day = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val time = remember { SimpleDateFormat("M月d日 HH:mm", Locale.getDefault()) }
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(Unit) {
        all = app.db.messageDao().recentDone(cid, 100000).filter {
            it.type != MessageType.HINT && it.type != MessageType.RECALLED && it.type != MessageType.SYSTEM
        }
    }

    val senders = buildList {
        add("" to "所有人")
        add(ME to myName)
        if (isGroup) members.values.forEach { add(it.id to meta.nick(it.id, it.name)) }
        else add(OTHER to vm.characterName())
    }

    fun search() {
        val key = keyword.trim()
        if (key.isEmpty() && sender.isEmpty() && date.isEmpty()) {
            needInput = true
            return
        }
        searched = key
        results = all.filter {
            (key.isEmpty() || it.content.contains(key, ignoreCase = true)) &&
                when (sender) {
                    "" -> true
                    ME -> it.role == "user"
                    OTHER -> it.role == "assistant"
                    else -> it.role == "assistant" && it.sender == sender
                } &&
                (date.isEmpty() || day.format(Date(it.createdAt)) == date)
        }.sortedByDescending { it.createdAt }.take(100)
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = colors.background) {
            Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                WebPageHeader("查找聊天记录", onBack = onClose) {}
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                    item {
                        FieldLabel("关键词")
                        FieldBox {
                            Box(Modifier.fillMaxWidth()) {
                                if (keyword.isEmpty()) {
                                    Text("输入要查找的关键词...", color = colors.onSurfaceVariant, fontSize = 16.sp)
                                }
                                BasicTextField(
                                    value = keyword,
                                    onValueChange = { keyword = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = colors.onSurface, fontSize = 16.sp),
                                    cursorBrush = SolidColor(colors.primary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        FieldLabel("人物")
                        FieldBox({ pickingSender = true }) {
                            Text(
                                senders.firstOrNull { it.first == sender }?.second.orEmpty(),
                                color = colors.onSurface, fontSize = 16.sp, modifier = Modifier.weight(1f)
                            )
                            Text("▾", color = colors.onSurfaceVariant, fontSize = 14.sp)
                        }
                        FieldLabel("日期")
                        FieldBox({ pickingDate = true }) {
                            Text(
                                date.ifEmpty { "年 / 月 / 日" },
                                color = if (date.isEmpty()) colors.onSurfaceVariant else colors.onSurface,
                                fontSize = 16.sp
                            )
                        }
                        Box(
                            Modifier.padding(top = 10.dp, bottom = 15.dp).fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp)).background(colors.primary)
                                .clickable { search() }.padding(vertical = 15.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("开始查找", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    val list = results
                    if (list == null || list.isEmpty()) {
                        item {
                            Text(
                                if (list == null) "输入条件开始搜索" else "未找到相关记录",
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 50.dp)
                            )
                        }
                    } else items(list, key = { it.id }) { m ->
                        val member = if (isGroup && m.role == "assistant") members[m.sender] else null
                        val name = when {
                            m.role == "user" -> myName
                            isGroup -> member?.let { meta.nick(it.id, it.name) } ?: "成员"
                            else -> vm.characterName()
                        }
                        val avatar = when {
                            m.role == "user" -> looks.picks[LookStore.myAvatar(cid)].orEmpty()
                            isGroup -> member?.avatarPath.orEmpty()
                            else -> character?.avatarPath.orEmpty()
                        }
                        val content = when (m.type) {
                            MessageType.STICKER -> "[表情]"
                            MessageType.IMAGE, MessageType.NAI_IMAGE -> "[图片]"
                            else -> m.content
                        }
                        Column(Modifier.fillMaxWidth().clickable { ChatJump.target.value = m; onClose() }) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FramedAvatar(avatar, name, 36.dp, "", Modifier, CircleShape)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            name, color = colors.onSurface, fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                                            maxLines = 1, overflow = TextOverflow.Ellipsis
                                        )
                                        Text(time.format(Date(m.createdAt)), color = colors.onSurfaceVariant, fontSize = 12.sp)
                                    }
                                    Text(
                                        highlight(content, searched),
                                        color = colors.onSurface, fontSize = 14.sp, lineHeight = 21.sp,
                                        maxLines = 3, overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            HorizontalDivider(color = colors.outlineVariant)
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
    if (pickingSender) {
        AppleChoiceDialog(
            title = "人物",
            options = senders,
            selected = setOf(sender),
            multi = false,
            emptyText = "",
            onConfirm = { sender = it.firstOrNull().orEmpty(); pickingSender = false },
            onDismiss = { pickingSender = false }
        )
    }
    if (needInput) {
        AppleDialog(
            title = "请至少输入一个搜索条件！",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { needInput = false }),
            onDismiss = { needInput = false }
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

/** 网页版的输入框：细边框、圆角 8。 */
@Composable
private fun FieldBox(onClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.padding(bottom = 20.dp).fillMaxWidth()
            .clip(RoundedCornerShape(8.dp)).background(colors.surface)
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(8.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}
