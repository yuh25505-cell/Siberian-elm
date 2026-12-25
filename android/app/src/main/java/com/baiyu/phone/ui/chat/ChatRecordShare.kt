package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.favorite.FavoriteStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.ScreenTopBar
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** 分享出去的记录里，一条消息写成什么字。 */
private fun recordLine(m: MessageEntity): String = when (m.type) {
    MessageType.TEXT -> ShareLinkCodec.decode(m.extra)?.let { "[链接] ${it.title}" }
        ?: if (LocationCodec.decode(m.content) != null) "[位置]" else m.content
    MessageType.VOICE -> "[语音消息: ${m.content}]"
    MessageType.IMAGE -> if (m.extra.startsWith("/")) "[图片]" else "[图片: ${m.content}]"
    MessageType.NAI_IMAGE -> "[NovelAI图片: ${m.content}]"
    MessageType.STICKER -> "[表情: ${m.content}]"
    MessageType.TRANSFER -> "[转账]"
    MessageType.RED_PACKET -> "[红包: ${m.content}]"
    MessageType.POLL -> "[投票: ${m.content}]"
    MessageType.WAIMAI -> "[外卖代付: ${m.content}]"
    MessageType.LOVERS_INVITE -> "[情侣空间邀请]"
    MessageType.KK_ITEM -> "[" + runCatching { JSONObject(m.extra).optString("head") }.getOrDefault("").ifBlank { "分享" } + "]"
    MessageType.RECALLED -> "[撤回了一条消息]"
    else -> m.content
}

/**
 * 把选中的消息打包发到一个聊天里。用分享卡片的消息种类存：content 是给AI看的整段记录，
 * extra 是卡片上显示的字和每一条记录，跟着聊天消息一起进备份。
 */
private suspend fun sendRecord(
    app: BaiyuApp,
    target: String,
    sourceName: String,
    lines: List<Triple<String, String, Boolean>>
) {
    val record = JSONArray()
    lines.forEach { (name, text, mine) -> record.put(JSONObject().put("n", name).put("t", text).put("u", mine)) }
    val all = lines.joinToString("\n") { "${it.first}: ${it.second}" }
    val forAi = "[系统提示：用户分享来一段聊天记录。这不是你和用户当前的对话，而是来自与“$sourceName”的另一场对话。" +
        "请阅读理解后，像真人一样自然地发表看法、感受或疑问。]\n[分享的聊天记录开始]\n$all\n[分享的聊天记录结束]"
    val extra = JSONObject()
        .put("head", "来自“$sourceName”的聊天记录")
        .put("content", lines.take(4).joinToString("\n") { "${it.first}: ${it.second}" })
        .put("foot", "聊天记录 · 共 ${lines.size} 条")
        .put("record", record)
    val now = System.currentTimeMillis()
    app.db.messageDao().save(
        MessageEntity(newId(), target, "user", forAi, MessageStatus.DONE, now, MessageType.KK_ITEM, extra.toString())
    )
    app.db.characterDao().touch(target, "[聊天记录]", now)
}

/** 多选里点了“收藏”时打个记号，下面的页面就只做收藏、不选人分享。 */
internal object FavoriteSelection {
    var pending = false

    fun take(): Boolean = pending.also { pending = false }
}

/** 把选中的消息存进收藏（跟着备份走），收藏过的不重复存。 */
@Composable
private fun FavoriteSelected(messages: List<MessageEntity>, nameOf: (MessageEntity) -> String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    var added by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        val store = FavoriteStore.get(app)
        var n = 0
        messages.forEach { m ->
            val author = if (m.role == "user") "我" else nameOf(m)
            val text = if (m.type == MessageType.TEXT || m.type == MessageType.VOICE) m.content else recordLine(m)
            if (store.items.value.none { it.source == "来自聊天" && it.author == author && it.text == text }) {
                store.add("来自聊天", author, text)
                n++
            }
        }
        added = n
    }
    added?.let { n ->
        AppleDialog(
            title = if (n > 0) "收藏成功" else "提示",
            message = if (n > 0) "已成功收藏 $n 条消息。" else "选中的消息都已经收藏过了。",
            onDismiss = onClose,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold, onClose))
        )
    }
}

/** 选分享给谁：整页列表，可以多选，单聊和群聊都能选。 */
@Composable
internal fun ShareRecordPage(
    sourceId: String,
    messages: List<MessageEntity>,
    nameOf: (MessageEntity) -> String,
    onClose: () -> Unit,
    onSent: (Int) -> Unit
) {
    val favoriteOnly = remember { FavoriteSelection.take() }
    if (favoriteOnly) {
        FavoriteSelected(messages, nameOf, onClose)
        return
    }
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val chats by produceState(emptyList<CharacterEntity>()) {
        value = app.db.characterDao().list().sortedByDescending { it.updatedAt }
    }
    var targets by remember { mutableStateOf(setOf<String>()) }
    var sending by remember { mutableStateOf(false) }
    val enabled = !sending && targets.isNotEmpty()

    fun send() {
        sending = true
        val lines = messages.map { Triple(nameOf(it), recordLine(it), it.role == "user") }
        scope.launch {
            val sourceName = chats.firstOrNull { it.id == sourceId }?.name.orEmpty()
            targets.forEach { sendRecord(app, it, sourceName, lines) }
            onSent(targets.size)
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = colors.background) {
            Column(Modifier.fillMaxSize()) {
                ScreenTopBar(
                    title = "分享给",
                    leading = { TextButton(onClick = onClose) { Text("取消", fontSize = 17.sp) } },
                    trailing = {
                        TextButton(onClick = { send() }, enabled = enabled) {
                            Text(
                                if (targets.isEmpty()) "发送" else "发送(${targets.size})",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                )
                LazyColumn(
                    Modifier.weight(1f).padding(16.dp).clip(RoundedCornerShape(12.dp)),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    items(chats, key = { it.id }) { c ->
                        val on = c.id in targets
                        Row(
                            Modifier.fillMaxWidth().background(colors.surface)
                                .clickable(enabled = !sending) { targets = if (on) targets - c.id else targets + c.id }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(22.dp).clip(CircleShape)
                                    .background(if (on) colors.primary else Color.Transparent)
                                    .border(1.5.dp, if (on) colors.primary else colors.outline, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (on) Text("✓", color = colors.onPrimary, fontSize = 13.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Avatar(c.avatarPath, c.name, 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(c.name, color = colors.onSurface, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                    }
                }
            }
        }
    }
}

/** 点开聊天记录卡片看全部内容。 */
@Composable
internal fun ChatRecordReader(title: String, record: JSONArray, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val lines = remember(record) { (0 until record.length()).mapNotNull { record.optJSONObject(it) } }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = colors.background) {
            Column(Modifier.fillMaxSize()) {
                ScreenTopBar(
                    title = title,
                    leading = { TextButton(onClick = onClose) { Text("完成", fontSize = 17.sp) } },
                    trailing = {}
                )
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth().navigationBarsPadding(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(lines) { line ->
                        val mine = line.optBoolean("u")
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = if (mine) Alignment.End else Alignment.Start
                        ) {
                            Text(line.optString("n"), color = colors.onSurfaceVariant, fontSize = 12.sp)
                            Text(
                                line.optString("t"),
                                color = if (mine) colors.onPrimary else colors.onSurface,
                                fontSize = 16.sp,
                                lineHeight = 22.sp,
                                modifier = Modifier.padding(top = 2.dp).widthIn(max = 280.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(if (mine) colors.primary else colors.surface)
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
