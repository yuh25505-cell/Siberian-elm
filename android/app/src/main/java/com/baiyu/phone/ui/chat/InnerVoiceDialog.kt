package com.baiyu.phone.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.settings.ChatLookStore
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.data.settings.VoiceStyle
import com.baiyu.phone.domain.reply.InnerVoiceCodec
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 心声弹窗：默认显示最新一条（服装/行为/心声/坏心思），右上角“历史”查看全部，可单条删除或清空，“样式”改标题和颜色。 */
@Composable
fun InnerVoiceDialog(
    items: List<MessageEntity>,
    charName: String,
    myName: String,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var history by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<MessageEntity?>(null) }
    var editing by remember { mutableStateOf(false) }
    val fmt = remember { SimpleDateFormat("M月d日 HH:mm", Locale.CHINA) }
    val context = LocalContext.current
    val app = context.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val cid = remember { AppState.openChatId.orEmpty() }
    val looks by ChatLookStore.get(context).value.collectAsState()
    val style = remember(looks) { VoiceStyle.decode(looks.of(cid).voice) }

    val lookStore = remember { LookStore.get(context) }
    val allLooks by lookStore.value.collectAsState()
    val backdrop = allLooks.picks[LookStore.voiceBg(cid)].orEmpty()
    var choosingBg by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) app.avatars.saveFromUri(uri)?.let { lookStore.pick(LookStore.voiceBg(cid), it) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .padding(24.dp)
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
        ) {
        if (backdrop.isNotBlank()) {
            AsyncImage(
                model = File(backdrop),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (!history) {
                    Text("关闭", fontSize = 17.sp, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable(onClick = onDismiss))
                    Text("样式", fontSize = 17.sp, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { editing = true })
                    Text("背景", fontSize = 17.sp, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { choosingBg = true })
                    Text("历史", fontSize = 17.sp, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { history = true })
                } else {
                    Text("返回", fontSize = 17.sp, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { history = false })
                    Text("历史心声", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text("全部清空", fontSize = 17.sp, color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.clickable { if (items.isNotEmpty()) confirmClear = true })
                }
            }
            if (!style.hideLine) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 12.dp)
            ) {
                if (items.isEmpty()) {
                    Text(
                        "还没有心声",
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                } else if (!history) {
                    BubbleAvatar(items.first(), null, "", Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp))
                    Text(
                        charName,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                    AdopterRow(
                        cid, myName, style.adopter.replace("{{user}}", myName.ifBlank { "你" }),
                        Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp, bottom = 10.dp)
                    )
                    VoiceCard(items.first(), style, Color.Transparent)
                } else {
                    items.forEach { m ->
                        Box(Modifier.padding(bottom = 12.dp)) {
                            VoiceCard(m, style, MaterialTheme.colorScheme.background, fmt.format(Date(m.createdAt)))
                            Text(
                                "删除",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.align(Alignment.TopEnd).clickable { deleting = m }.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (choosingBg) {
        AppleDialog(
            title = "更换心声背景",
            onDismiss = { choosingBg = false },
            actions = listOf(
                AppleAction("上传新背景") { choosingBg = false; picker.launch("image/*") },
                AppleAction("恢复默认") { choosingBg = false; lookStore.pick(LookStore.voiceBg(cid), "") },
                AppleAction("取消", AppleAction.Style.Bold) { choosingBg = false }
            )
        )
    }

    if (editing) VoiceStyleEditor(cid) { editing = false }

    deleting?.let { m ->
        AppleDialog(
            title = "确认删除",
            message = "确定要删除这条心声记录吗？",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    deleting = null
                    scope.launch { app.db.messageDao().delete(m.id) }
                }
            )
        )
    }

    if (confirmClear) {
        AppleDialog(
            title = "清空历史心声？",
            message = "清空后无法恢复",
            onDismiss = { confirmClear = false },
            actions = listOf(
                AppleAction("取消") { confirmClear = false },
                AppleAction("清空", AppleAction.Style.Destructive) {
                    confirmClear = false
                    history = false
                    onClear()
                }
            )
        )
    }
}

@Composable
private fun AdopterRow(cid: String, myName: String, label: String, modifier: Modifier) {
    val context = LocalContext.current
    val looks by LookStore.get(context).value.collectAsState()
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Avatar(looks.picks[LookStore.myAvatar(cid)].orEmpty(), myName, 22.dp)
        Text(label, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 一张心声卡片：选了卡片颜色时，文字按底色深浅自动用黑或白。 */
@Composable
private fun VoiceCard(m: MessageEntity, style: VoiceStyle, plain: Color, time: String = "") {
    val surface = MaterialTheme.colorScheme.surface
    val custom = style.card.isNotBlank()
    val background = if (custom) hexColor(style.card, plain).copy(alpha = style.alpha) else plain
    val text = if (!custom) MaterialTheme.colorScheme.onSurface
    else if (background.compositeOver(surface).luminance() > 0.4f) Color.Black else Color.White
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .padding(12.dp)
    ) {
        if (time.isNotEmpty()) {
            Text(time, fontSize = 14.sp, color = text.copy(alpha = 0.6f), modifier = Modifier.padding(bottom = 8.dp))
        }
        InnerVoiceBlock(m, style, text)
    }
}

@Composable
private fun InnerVoiceBlock(m: MessageEntity, style: VoiceStyle, textColor: Color) {
    val v = remember(m.content) { InnerVoiceCodec.decode(m.content) }
    if (v == null) {
        Text(m.content, fontSize = 15.sp, lineHeight = 22.sp, color = textColor)
        return
    }
    val values = listOf(v.clothing, v.behavior, v.thoughts, v.naughty)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        style.items.forEachIndexed { i, item ->
            VoiceField(item.label, values[i], hexColor(item.color, textColor), textColor)
        }
    }
}

@Composable
private fun VoiceField(label: String, text: String, color: Color, textColor: Color) {
    Column {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = color)
        Text(
            text.ifBlank { "—" },
            fontSize = 15.sp,
            lineHeight = 22.sp,
            color = textColor,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}
