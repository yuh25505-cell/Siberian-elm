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
import androidx.compose.ui.text.style.TextAlign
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
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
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

/** who 是说话人的编号（我的消息写成 me:聊天编号），查看时按它找头像。 */
private data class RecordItem(val name: String, val text: String, val mine: Boolean, val who: String)

/**
 * 把选中的消息打包发到一个聊天里。用分享卡片的消息种类存：content 是给AI看的整段记录，
 * extra 是卡片上显示的字和每一条记录，跟着聊天消息一起进备份。
 */
private suspend fun sendRecord(app: BaiyuApp, target: String, sourceName: String, lines: List<RecordItem>) {
    val record = JSONArray()
    lines.forEach { record.put(JSONObject().put("n", it.name).put("t", it.text).put("u", it.mine).put("s", it.who)) }
    val all = lines.joinToString("\n") { "${it.name}: ${it.text}" }
    val forAi = "[系统提示：用户分享来一段聊天记录。这不是你和用户当前的对话，而是来自与“$sourceName”的另一场对话。" +
        "请阅读理解后，像真人一样自然地发表看法、感受或疑问。]\n[分享的聊天记录开始]\n$all\n[分享的聊天记录结束]"
    val extra = JSONObject()
        .put("head", "来自“$sourceName”的聊天记录")
        .put("content", lines.take(4).joinToString("\n") { "${it.name}: ${it.text}" })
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

/** 网页版样子的居中大弹窗：标题、内容、底部按钮。 */
@Composable
private fun RecordModal(
    title: String,
    height: Float,
    onClose: () -> Unit,
    footer: @Composable RowScope.() -> Unit,
    body: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.9f).fillMaxHeight(height).clip(RoundedCornerShape(15.dp)).background(colors.surface)
        ) {
            Text(
                title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface,
                textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(15.dp)
            )
            HorizontalDivider(color = colors.outlineVariant)
            Column(Modifier.weight(1f).fillMaxWidth(), content = body)
            HorizontalDivider(color = colors.outlineVariant)
            Row(Modifier.fillMaxWidth().padding(15.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), content = footer)
        }
    }
}

@Composable
private fun ModalButton(text: String, filled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.clip(RoundedCornerShape(8.dp))
            .background(if (filled) colors.primary else Color.Transparent)
            .border(1.dp, colors.primary, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 16.sp, color = if (filled) colors.onPrimary else colors.primary)
    }
}

/** 选分享给谁：居中弹窗，可以多选，单聊和群聊都能选。 */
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
    var empty by remember { mutableStateOf(false) }

    fun send() {
        if (sending) return
        if (targets.isEmpty()) {
            empty = true
            return
        }
        sending = true
        val lines = messages.map {
            val mine = it.role == "user"
            val who = when {
                mine -> "me:$sourceId"
                it.sender.isNotBlank() -> it.sender
                else -> sourceId
            }
            RecordItem(nameOf(it), recordLine(it), mine, who)
        }
        scope.launch {
            val sourceName = chats.firstOrNull { it.id == sourceId }?.name.orEmpty()
            targets.forEach { sendRecord(app, it, sourceName, lines) }
            onSent(targets.size)
        }
    }

    RecordModal(
        title = "分享到...",
        height = 0.7f,
        onClose = onClose,
        footer = {
            ModalButton("取消", false, Modifier.weight(1f), onClose)
            ModalButton("确认分享", true, Modifier.weight(1f)) { send() }
        }
    ) {
        LazyColumn(Modifier.fillMaxSize()) {
            items(chats, key = { it.id }) { c ->
                val on = c.id in targets
                Row(
                    Modifier.fillMaxWidth()
                        .clickable(enabled = !sending) { targets = if (on) targets - c.id else targets + c.id }
                        .padding(horizontal = 15.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(20.dp).clip(CircleShape)
                            .background(if (on) colors.primary else Color.Transparent)
                            .border(2.dp, if (on) colors.primary else colors.outline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (on) Text("✓", color = colors.onPrimary, fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(15.dp))
                    Avatar(c.avatarPath, c.name, 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        c.name, color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                HorizontalDivider(color = colors.outlineVariant)
            }
        }
    }

    if (empty) {
        AppleDialog(
            title = "提示",
            message = "请至少选择一个要分享的聊天。",
            onDismiss = { empty = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { empty = false })
        )
    }
}

/** 点开聊天记录卡片看全部内容。 */
@Composable
internal fun ChatRecordReader(title: String, record: JSONArray, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val colors = MaterialTheme.colorScheme
    val lines = remember(record) { (0 until record.length()).mapNotNull { record.optJSONObject(it) } }
    val looks by LookStore.get(app).value.collectAsState()
    val chars by produceState(emptyMap<String, CharacterEntity>()) {
        value = app.db.characterDao().list().associateBy { it.id }
    }
    RecordModal(
        title = title,
        height = 0.8f,
        onClose = onClose,
        footer = { ModalButton("关闭", true, Modifier.weight(1f), onClose) }
    ) {
        LazyColumn(
            Modifier.fillMaxSize().background(colors.background),
            contentPadding = PaddingValues(15.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            items(lines) { line ->
                val mine = line.optBoolean("u")
                val name = line.optString("n")
                val who = line.optString("s")
                val avatar = if (who.startsWith("me:")) {
                    looks.picks[LookStore.myAvatar(who.removePrefix("me:"))].orEmpty()
                } else {
                    chars[who]?.avatarPath.orEmpty()
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                ) {
                    if (!mine) {
                        Avatar(avatar, name, 38.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                        Text(name, color = colors.onSurfaceVariant, fontSize = 12.sp)
                        Text(
                            line.optString("t"),
                            color = if (mine) colors.onPrimary else colors.onSurface,
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                            modifier = Modifier.padding(top = 2.dp).widthIn(max = 220.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (mine) colors.primary else colors.surface)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                    if (mine) {
                        Spacer(Modifier.width(8.dp))
                        Avatar(avatar, name, 38.dp)
                    }
                }
            }
        }
    }
}
