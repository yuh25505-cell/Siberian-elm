package com.baiyu.phone.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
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
import com.baiyu.phone.ui.components.FramedAvatar
import com.baiyu.phone.ui.components.WebIcon
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val ICON_EDIT = "M12 20h9 M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z"
private const val ICON_IMAGE =
    "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z M7 8.5a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0-3 0 M21 15L16 10L5 21"
private const val ICON_CLOCK = "M2 12a10 10 0 1 0 20 0a10 10 0 1 0-20 0 M12 6L12 12L16 14"

private val Accent = Color(0xFFFF8A80)
private val Ring = Color(0xFFFF8FAB)

/** 网页版四个小标签的默认颜色：服装、行为、心声、坏心思。 */
private val labelColors = listOf(Color(0xFFF0A1A8), Color(0xFF81C784), Color(0xFF64B5F6), Color(0xFFBA68C8))

/** 心声弹窗，网页版样子：头像、名字、领养人、四张卡片；右上角改样式、换背景、看历史。 */
@Composable
fun InnerVoiceDialog(
    items: List<MessageEntity>,
    charName: String,
    myName: String,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val emptyAtOpen = remember { items.isEmpty() }
    if (emptyAtOpen) {
        AppleDialog(
            title = "还没有捕捉到Ta的心声哦，试着再聊一句吧！",
            onDismiss = onDismiss,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold, onClick = onDismiss))
        )
        return
    }
    var history by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<MessageEntity?>(null) }
    var editing by remember { mutableStateOf(false) }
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

    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val panel = if (history) {
        if (dark) Color(0xFF1C1C1E) else Color(0xFFF5F5F5)
    } else {
        if (dark) Color(0xFF241D1F) else Color(0xFFFFFAFB)
    }
    val line = if (dark) Color(0xFF4A353A) else Color(0xFFFFE4E1)
    val strong = if (dark) Color(0xFFF2F2F2) else Color(0xFF333333)
    val soft = if (dark) Color(0xFFB0B0B5) else Color(0xFF666666)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .padding(20.dp)
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .then(if (history) Modifier.fillMaxHeight(0.8f) else Modifier.heightIn(max = 600.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(panel)
                .border(1.dp, line, RoundedCornerShape(14.dp))
        ) {
            if (!history && backdrop.isNotBlank()) {
                AsyncImage(
                    model = File(backdrop),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (!history) {
                        Text(
                            "×", fontSize = 26.sp, color = Accent,
                            modifier = Modifier.clickable(onClick = onDismiss).padding(horizontal = 6.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            WebIcon(ICON_EDIT, "编辑心声面板", Accent) { editing = true }
                            WebIcon(ICON_IMAGE, "更换背景", Accent) { choosingBg = true }
                            WebIcon(ICON_CLOCK, "历史心声", Accent) { history = true }
                        }
                    } else {
                        Text(
                            "返回", fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { history = false }
                        )
                        Text("历史心声", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = strong)
                        Text(
                            "全部清空", fontSize = 14.sp, color = Color(0xFFFF3B30),
                            modifier = Modifier.clickable { if (items.isNotEmpty()) confirmClear = true }
                        )
                    }
                }
                if (!style.hideLine) HorizontalDivider(color = if (history) MaterialTheme.colorScheme.outlineVariant else line)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    if (history) {
                        History(items, style, dark) { deleting = it }
                    } else if (items.isNotEmpty()) {
                        Column(
                            Modifier.fillMaxWidth().padding(15.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CharAvatar(cid, charName)
                            Text(
                                charName, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = strong,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                            Row(
                                Modifier.padding(top = 8.dp, bottom = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Avatar(allLooks.picks[LookStore.myAvatar(cid)].orEmpty(), myName, 24.dp)
                                Text(
                                    style.adopter.replace("{{user}}", myName.ifBlank { "你" }),
                                    fontSize = 13.sp, color = soft
                                )
                            }
                            VoiceCards(items.first(), style, dark)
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
                    onClear()
                }
            )
        )
    }
}

/** 角色大头像：有头像框就戴框，没有就加一圈粉色描边。 */
@Composable
private fun CharAvatar(cid: String, name: String) {
    val context = LocalContext.current
    val app = context.applicationContext as BaiyuApp
    val looks by LookStore.get(context).value.collectAsState()
    val flow = remember(cid) { app.db.characterDao().observe(cid) }
    val c by flow.collectAsState(initial = null)
    val frame = looks.picks[LookStore.aiFrame(cid)].orEmpty()
    val ring = if (frame.isBlank()) Modifier.border(1.5.dp, Ring, CircleShape) else Modifier
    Box(ring.background(Color.White, CircleShape).padding(4.dp)) {
        FramedAvatar(c?.avatarPath.orEmpty(), c?.name ?: name, 57.dp, frame, Modifier, CircleShape)
    }
}

/** 四张半透明卡片，每张顶上一个彩色小标签。 */
@Composable
private fun VoiceCards(m: MessageEntity, style: VoiceStyle, dark: Boolean) {
    val v = remember(m.content) { InnerVoiceCodec.decode(m.content) }
    val plain = if (dark) Color(0xFF2C2C2E) else Color.White
    val custom = style.card.isNotBlank()
    val card = if (custom) hexColor(style.card, plain).copy(alpha = style.alpha) else plain.copy(alpha = 0.7f)
    val text = if (custom) {
        if (card.compositeOver(plain).luminance() > 0.4f) Color(0xFF555555) else Color.White
    } else {
        if (dark) Color(0xFFDDDDDD) else Color(0xFF555555)
    }
    val shape = RoundedCornerShape(16.dp)

    @Composable
    fun Card(content: @Composable () -> Unit) {
        Column(
            Modifier.fillMaxWidth()
                .shadow(if (card.alpha >= 1f) 3.dp else 0.dp, shape)
                .clip(shape)
                .background(card)
                .border(1.dp, Color.White.copy(alpha = if (dark) 0.1f else 0.9f), shape)
                .padding(15.dp)
        ) { content() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
        if (v == null) {
            Card { Text(m.content, fontSize = 15.sp, lineHeight = 24.sp, color = text) }
        } else style.items.forEachIndexed { i, item ->
            val values = listOf(v.clothing, v.behavior, v.thoughts, v.naughty)
            Card {
                Text(
                    item.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                    modifier = Modifier
                        .background(hexColor(item.color, labelColors[i % 4]), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
                Text(
                    values[i].ifBlank { "..." }, fontSize = 15.sp, lineHeight = 24.sp, color = text,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

/** 历史心声列表：时间、四行内容，右上角 × 删除。 */
@Composable
private fun History(items: List<MessageEntity>, style: VoiceStyle, dark: Boolean, onDelete: (MessageEntity) -> Unit) {
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA) }
    val card = if (dark) Color(0xFF2C2C2E) else Color.White
    val text = if (dark) Color(0xFFDDDDDD) else Color(0xFF444444)
    if (items.isEmpty()) {
        Text(
            "还没有历史记录", fontSize = 15.sp, color = Color(0xFF888888), textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(20.dp)
        )
    }
    items.forEach { m ->
        val v = remember(m.content) { InnerVoiceCodec.decode(m.content) }
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp)
                .clip(RoundedCornerShape(8.dp)).background(card)
        ) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Text(fmt.format(Date(m.createdAt)), fontSize = 11.sp, color = Color(0xFF999999))
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                if (v == null) {
                    Text(m.content, fontSize = 13.sp, lineHeight = 20.sp, color = text)
                } else {
                    val values = listOf(v.clothing, v.behavior, v.thoughts, v.naughty)
                    style.items.forEachIndexed { i, item ->
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 12.sp)) { append("${item.label}: ") }
                                append(values[i].ifBlank { "..." })
                            },
                            fontSize = 13.sp, lineHeight = 20.sp, color = text,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                }
            }
            Text(
                "×", fontSize = 20.sp, color = Color(0xFF999999),
                modifier = Modifier.align(Alignment.TopEnd).clickable { onDelete(m) }.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}
