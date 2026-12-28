package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.common.PendingLovers
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.domain.template.CardKind
import com.baiyu.phone.domain.template.CardStyle
import com.baiyu.phone.ui.forum.ForumPostOverlay
import com.baiyu.phone.ui.lovers.LoversScreen
import org.json.JSONObject

private enum class ShareStyle { CART, BOOK, LINK, DIARY, BORROW, CLUE }

private class ShareText(
    val head: String,
    val meta: String,
    val content: String,
    val foot: String,
    val answered: Boolean
)

/**
 * 分享卡片：查岗线索、转发的帖子、分享的连载、购物车代付请求、分享的聊天记录、日记提醒、借钱。
 * 每种按网页版各自的样子显示。
 * extra 里有 head/foot 就用它们，没有就按查岗线索显示。
 * extra 里有 postId 且 openable 时，点一下打开那篇帖子；有 record 时点开看聊天记录；有 lovers 时打开情侣空间日记页；
 * 有 payId 时底部显示代付结果。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KkShareCard(m: MessageEntity, onTap: () -> Unit, onLongPress: () -> Unit, openable: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val info = remember(m.extra) { runCatching { JSONObject(m.extra) }.getOrDefault(JSONObject()) }
    if (info.has("ratingType")) {
        DateChatCard(m, info, onTap, onLongPress, openable)
        return
    }
    val head = info.optString("head").ifBlank { "🔍 查岗线索：${info.optString("item")}" }
    val payId = info.optString("payId")
    val foot = if (payId.isBlank()) {
        info.optString("foot").ifBlank { "来源：${info.optString("area")}" }
    } else {
        payStatus(payId)
    }
    val postId = info.optString("postId")
    val record = info.optJSONArray("record")
    val answered = payId.isNotBlank() && (foot.startsWith("✅") || foot.startsWith("✖"))
    val kind = when {
        payId.isNotBlank() -> ShareStyle.CART
        info.optBoolean("book") -> ShareStyle.BOOK
        postId.isNotBlank() || record != null -> ShareStyle.LINK
        info.optBoolean("lovers") -> ShareStyle.DIARY
        head.contains("借钱") || head.contains("借款") || head.contains("借条") -> ShareStyle.BORROW
        else -> ShareStyle.CLUE
    }
    val text = ShareText(head, info.optString("meta"), info.optString("content", m.content), foot, answered)
    val style = LocalPageTemplate.current.card(CardKind.SHARE)
    var opened by remember(m.extra) { mutableStateOf(false) }
    var reading by remember(m.extra) { mutableStateOf(false) }
    var space by remember(m.extra) { mutableStateOf(false) }
    // 帖子、聊天记录或情侣空间打开时固定住这条消息，聊天来了新回复也不会把打开的页面关掉
    val pinnable = LocalPinnableContainer.current
    DisposableEffect(opened, reading, space, pinnable) {
        val handle = if (opened || reading || space) pinnable?.pin() else null
        onDispose { handle?.release() }
    }
    val click = Modifier.combinedClickable(
        onClick = {
            if (openable && record != null) reading = true
            else if (openable && postId.isNotBlank()) opened = true
            else if (openable && info.optBoolean("lovers")) {
                PendingLovers.cid = m.characterId
                PendingLovers.dismiss = { space = false }
                space = true
            } else onTap()
        },
        onLongClick = onLongPress
    )
    when (kind) {
        ShareStyle.CART -> CartShare(text, style, click)
        ShareStyle.BOOK -> BookShare(text, style, click)
        ShareStyle.LINK -> LinkShare(text, style, click)
        ShareStyle.DIARY -> DiaryShare(text, style, click)
        ShareStyle.BORROW -> BorrowShare(text, style, click)
        ShareStyle.CLUE -> ClueShare(text, style, click)
    }
    if (opened) ForumPostOverlay(postId) { opened = false }
    if (reading && record != null) ChatRecordReader(head, record) { reading = false }
    if (space) {
        Dialog(onDismissRequest = { space = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = colors.background) { LoversScreen() }
        }
    }
}

/** 卡片底色：模板写了就用模板的，已处理的优先用结束底色。 */
@Composable
private fun shareFill(style: CardStyle, answered: Boolean, web: List<Color>): Brush {
    val custom = if (answered) style.doneFill?.current() ?: style.fill?.current() else style.fill?.current()
    return when {
        custom != null -> SolidColor(custom)
        web.size == 1 -> SolidColor(web[0])
        else -> Brush.linearGradient(web)
    }
}

@Composable
private fun CartShare(t: ShareText, style: CardStyle, click: Modifier) {
    val web = webCardColors()
    val dark = webDark()
    val fg = style.text?.current()
    val paid = t.foot.startsWith("✅")
    val rejected = t.foot.startsWith("✖")
    val state = when {
        paid -> Color(0xFF4CAF50)
        rejected -> Color(0xFFF44336)
        else -> Color(0xFF007BFF)
    }
    val line = if (paid || rejected) state else web.line
    Column(
        Modifier
            .width(230.dp)
            .alpha(if (rejected) 0.8f else 1f)
            .cardFrame(style, style.corner(12), shareFill(style, t.answered, listOf(web.card)), line)
            .then(click)
    ) {
        Text(
            t.head,
            color = Color(0xFFFFA000),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .fillMaxWidth()
                .background(if (dark) Color(0xFF3D3318) else Color(0xFFFFF8E1))
                .padding(horizontal = 15.dp, vertical = 12.dp)
        )
        Column(Modifier.fillMaxWidth().padding(15.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (t.meta.isNotBlank()) Text(t.meta, color = fg ?: web.sub, fontSize = 12.sp)
            Text(
                t.content,
                color = fg ?: web.title,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                textAlign = TextAlign.Center,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                t.foot,
                color = state,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}

@Composable
private fun BookShare(t: ShareText, style: CardStyle, click: Modifier) {
    val web = webCardColors()
    val dark = webDark()
    val fg = style.text?.current()
    val brown = if (dark) Color(0xFFD9B48A) else Color(0xFF8C6239)
    Row(
        Modifier
            .width(240.dp)
            .height(IntrinsicSize.Min)
            .cardFrame(
                style, style.corner(12), shareFill(style, false, listOf(web.card)),
                if (dark) web.line else Color(0xFFE6D8C6)
            )
            .then(click)
    ) {
        Box(
            Modifier.width(8.dp).fillMaxHeight()
                .background(Brush.verticalGradient(listOf(Color(0xFFC69C6D), Color(0xFFB38658))))
        )
        Column(
            Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                "连载",
                color = brown,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (dark) Color(0xFF3D3020) else Color(0xFFF6E9D8))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Text(
                t.head,
                color = fg ?: if (dark) web.title else Color(0xFF2B1A10),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            if (t.meta.isNotBlank()) Text(t.meta, color = web.sub, fontSize = 12.sp)
            Text(
                t.content,
                color = fg ?: if (dark) Color(0xFFD6C7B8) else Color(0xFF5A4A3C),
                fontSize = 13.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(t.foot, color = brown, fontSize = 12.sp)
        }
    }
}

@Composable
private fun LinkShare(t: ShareText, style: CardStyle, click: Modifier) {
    val web = webCardColors()
    val fg = style.text?.current()
    Column(
        Modifier
            .width(210.dp)
            .cardFrame(style, style.corner(10), shareFill(style, false, listOf(web.card)), web.line)
            .then(click)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            t.head,
            color = fg ?: web.title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (t.meta.isNotBlank()) Text(t.meta, color = web.sub, fontSize = 12.sp)
        Text(
            t.content,
            color = fg?.copy(alpha = 0.7f) ?: web.sub,
            fontSize = 13.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Text(t.foot, color = web.sub, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun DiaryShare(t: ShareText, style: CardStyle, click: Modifier) {
    val dark = webDark()
    val fg = style.text?.current()
    val pink = if (dark) Color(0xFFFF9DB8) else Color(0xFFC85C7C)
    val back = if (dark) listOf(Color(0xFF3D2730), Color(0xFF38222A)) else listOf(Color(0xFFFFF5F8), Color(0xFFFFEBEE))
    Column(
        Modifier
            .width(220.dp)
            .cardFrame(
                style, style.corner(12), shareFill(style, false, back),
                if (dark) Color(0xFF5A3A46) else Color(0xFFFFDDE1)
            )
            .then(click)
            .padding(15.dp)
    ) {
        Text(t.head, color = pink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Box(Modifier.padding(top = 8.dp, bottom = 10.dp).fillMaxWidth().height(1.dp).background(pink.copy(alpha = 0.2f)))
        Text(
            t.content,
            color = fg ?: if (dark) Color(0xFFEBDDE0) else Color(0xFF5C474B),
            fontSize = 14.sp,
            lineHeight = 22.sp,
            maxLines = 8,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            t.foot,
            color = pink,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        )
    }
}

@Composable
private fun BorrowShare(t: ShareText, style: CardStyle, click: Modifier) {
    val fg = style.text?.current() ?: Color.White
    Column(
        Modifier
            .width(220.dp)
            .cardFrame(style, style.corner(12), shareFill(style, false, listOf(Color(0xFFE0C3FC), Color(0xFF8EC5FC))))
            .then(click)
            .padding(15.dp)
    ) {
        Text(t.head, color = fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Box(Modifier.padding(top = 8.dp, bottom = 10.dp).fillMaxWidth().height(1.dp).background(fg.copy(alpha = 0.3f)))
        if (t.meta.isNotBlank()) Text(t.meta, color = fg, fontSize = 13.sp)
        Text(t.content, color = fg, fontSize = 14.sp, lineHeight = 21.sp, maxLines = 8, overflow = TextOverflow.Ellipsis)
        Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(1.dp).background(fg.copy(alpha = 0.2f)))
        Text(t.foot, color = fg.copy(alpha = 0.9f), fontSize = 12.sp)
    }
}

@Composable
private fun ClueShare(t: ShareText, style: CardStyle, click: Modifier) {
    val dark = webDark()
    val ink = style.text?.current() ?: if (dark) Color(0xFFF0DFC8) else Color(0xFF5D4037)
    val back = if (dark) listOf(Color(0xFF3D3318), Color(0xFF4A3B12)) else listOf(Color(0xFFFFF8E1), Color(0xFFFFECB3))
    Row(
        Modifier
            .width(232.dp)
            .height(IntrinsicSize.Min)
            .cardFrame(
                style, style.corner(12), shareFill(style, false, back),
                if (dark) Color(0xFF6B5A20) else Color(0xFFFFE082)
            )
            .then(click)
    ) {
        Box(
            Modifier.padding(vertical = 15.dp).width(4.dp).fillMaxHeight()
                .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                .background(Color(0xFFFFCA28))
        )
        Column(Modifier.weight(1f).padding(start = 11.dp, end = 15.dp, top = 12.dp, bottom = 12.dp)) {
            Text(t.head, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Box(Modifier.padding(vertical = 8.dp).fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.2f)))
            if (t.meta.isNotBlank()) Text(t.meta, color = ink.copy(alpha = 0.7f), fontSize = 12.sp)
            Text(
                t.content,
                color = ink,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                t.foot,
                color = ink.copy(alpha = 0.6f),
                fontSize = 10.sp,
                fontStyle = FontStyle.Italic,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
        }
    }
}

/** 代付请求现在的结果，跟着桃宝数据实时变。 */
@Composable
private fun payStatus(id: String): String {
    val context = LocalContext.current.applicationContext
    val store = remember { TaobaoStore.get(context) }
    val state by store.value.collectAsStateWithLifecycle()
    val r = state.requests.firstOrNull { it.id == id } ?: return "请求已失效"
    val status = when (r.status) {
        "paid" -> "✅ 已代付"
        "rejected" -> "✖ 已拒绝"
        else -> "等待回应"
    }
    return if (r.note.isBlank()) status else "$status · ${r.note}"
}
