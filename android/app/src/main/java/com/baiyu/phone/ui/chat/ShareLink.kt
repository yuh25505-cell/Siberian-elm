package com.baiyu.phone.ui.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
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
import com.baiyu.phone.ui.components.WebAlert
import com.baiyu.phone.ui.components.WebField
import com.baiyu.phone.ui.components.WebLabel
import com.baiyu.phone.ui.components.WebModal
import com.baiyu.phone.ui.components.WebModalButton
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

/** 聊天气泡里的链接卡片。textColor 是页面模板写的字色。 */
@Composable
internal fun ShareLinkBody(l: ShareLink, textColor: Color? = null) {
    if (isGiftCard(l)) {
        GiftCardBody(l)
        return
    }
    val web = webCardColors()
    val main = textColor ?: web.title
    val sub = textColor?.copy(alpha = 0.7f) ?: web.sub
    Column(Modifier.width(186.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            l.title.ifBlank { "无标题" },
            color = main,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            l.description.ifBlank { "点击查看详情..." },
            color = sub,
            fontSize = 13.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            Modifier.padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Canvas(Modifier.size(14.dp)) {
                val w = 1.3.dp.toPx()
                drawCircle(sub, radius = (size.minDimension - w) / 2, style = Stroke(w))
                drawLine(sub, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), w)
                drawOval(sub, Offset(size.width * 0.3f, w / 2), Size(size.width * 0.4f, size.height - w), style = Stroke(w))
            }
            Text(l.source.ifBlank { "链接分享" }, color = sub, fontSize = 12.sp)
        }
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
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var missing by remember { mutableStateOf(false) }

    fun send() {
        if (sending) return
        if (title.isBlank()) {
            missing = true
            return
        }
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

    WebModal(
        title = "分享链接",
        onDismiss = onClose,
        footer = {
            WebModalButton("取消", false, Modifier.weight(1f), onClose)
            WebModalButton("分享", true, Modifier.weight(1f)) { send() }
        }
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(15.dp)) {
            WebLabel("标题")
            WebField(title, { title = it }, "输入文章或链接的标题")
            WebLabel("摘要 (可选)", Modifier.padding(top = 20.dp))
            WebField(description, { description = it }, "简单描述一下链接内容", lines = 2)
            WebLabel("来源名称 (可选)", Modifier.padding(top = 20.dp))
            WebField(source, { source = it }, "例如：知乎日报、B站")
            WebLabel("完整内容 (可选，用于浏览器内显示)", Modifier.padding(top = 20.dp))
            WebField(content, { content = it }, "粘贴或输入完整的文章内容", lines = 4)
        }
    }

    if (missing) {
        WebAlert("标题是必填项哦！") { missing = false }
    }
}
