package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.ui.components.ScreenTopBar
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 分享链接：标题、摘要、来源、正文。 */
internal data class ShareLink(val title: String, val description: String, val source: String, val content: String)

/**
 * 链接按普通文字消息存：content 是给AI看的整段话，extra 是卡片内容。
 * extra 前面加 link 开头，避免被当成引用回复。
 */
internal object ShareLinkCodec {
    private const val PREFIX = "link\n"

    fun encode(l: ShareLink): String = PREFIX + JSONObject()
        .put("title", l.title)
        .put("description", l.description)
        .put("source", l.source)
        .put("content", l.content)
        .toString()

    fun decode(raw: String): ShareLink? {
        if (!raw.startsWith(PREFIX)) return null
        return runCatching {
            val o = JSONObject(raw.removePrefix(PREFIX))
            ShareLink(o.optString("title"), o.optString("description"), o.optString("source"), o.optString("content"))
        }.getOrNull()
    }

    fun forAi(l: ShareLink): String =
        "[分享链接] 来源：${l.source.ifBlank { "未知" }}\n标题：${l.title}\n摘要：${l.description}\n正文：${l.content}"
}

/** 聊天气泡里的链接卡片。 */
@Composable
internal fun ShareLinkBody(l: ShareLink) {
    if (isGiftCard(l)) {
        GiftCardBody(l)
        return
    }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.width(220.dp)) {
        Text(l.title, color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (l.description.isNotBlank()) {
            Text(l.description, color = colors.onSurfaceVariant, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text(l.source.ifBlank { "链接" }, color = colors.onSurfaceVariant, fontSize = 12.sp)
    }
}

/** 点开卡片看全文。 */
@Composable
internal fun ShareLinkReader(l: ShareLink, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = colors.background) {
            Column(Modifier.fillMaxSize()) {
                ScreenTopBar(
                    title = l.source.ifBlank { "文章详情" },
                    leading = { TextButton(onClick = onClose) { Text("完成", fontSize = 17.sp) } },
                    trailing = {}
                )
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp).navigationBarsPadding()) {
                    Text(l.title, color = colors.onBackground, fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "来源: ${l.source.ifBlank { "未知" }}",
                        color = colors.onSurfaceVariant,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Text(
                        l.content.ifBlank { "内容为空。" },
                        color = colors.onBackground,
                        fontSize = 17.sp,
                        lineHeight = 28.sp,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }
        }
    }
}

/** 填写链接内容的居中弹窗。 */
@Composable
internal fun ShareLinkDialog(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val enabled = !sending && title.isNotBlank()

    fun send() {
        val cid = AppState.openChatId ?: return
        sending = true
        val link = ShareLink(title.trim(), description.trim(), source.trim(), content.trim())
        scope.launch {
            val now = System.currentTimeMillis()
            app.db.messageDao().save(
                MessageEntity(newId(), cid, "user", ShareLinkCodec.forAi(link), MessageStatus.DONE, now, MessageType.TEXT, ShareLinkCodec.encode(link))
            )
            app.db.characterDao().touch(cid, "[链接]", now)
            onClose()
        }
    }

    @Composable
    fun field(value: String, hint: String, lines: Int, onChange: (String) -> Unit) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.background)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (value.isEmpty()) Text(hint, color = colors.onSurfaceVariant, fontSize = 16.sp)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = lines == 1,
                minLines = lines,
                maxLines = if (lines == 1) 1 else 6,
                textStyle = TextStyle(color = colors.onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(14.dp), color = colors.surface) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "分享链接",
                    color = colors.onSurface,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 18.dp, bottom = 10.dp)
                )
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    field(title, "标题", 1) { title = it }
                    field(description, "摘要", 1) { description = it }
                    field(source, "来源", 1) { source = it }
                    field(content, "正文", 4) { content = it }
                }
                HorizontalDivider(Modifier.padding(top = 12.dp))
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Box(Modifier.weight(1f).clickable(onClick = onClose).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text("取消", color = colors.primary, fontSize = 17.sp)
                    }
                    VerticalDivider()
                    Box(Modifier.weight(1f).clickable(enabled = enabled) { send() }.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "分享",
                            color = colors.primary.copy(alpha = if (enabled) 1f else 0.4f),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
