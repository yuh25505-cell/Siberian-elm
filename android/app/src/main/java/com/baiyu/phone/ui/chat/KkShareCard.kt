package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import com.baiyu.phone.ui.forum.ForumPostOverlay
import com.baiyu.phone.ui.lovers.LoversScreen
import org.json.JSONObject

/**
 * 分享卡片：查岗线索、转发的帖子、分享的连载、购物车代付请求、分享的聊天记录、日记提醒。
 * extra 里有 head/foot 就用它们，没有就按查岗线索显示；book 为 true 时左边带书脊。
 * extra 里有 postId 且 openable 时，点一下打开那篇帖子；有 record 时点开看聊天记录；有 lovers 时打开情侣空间日记页；
 * 有 payId 时底部显示代付结果。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KkShareCard(m: MessageEntity, onTap: () -> Unit, onLongPress: () -> Unit, openable: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val info = remember(m.extra) { runCatching { JSONObject(m.extra) }.getOrDefault(JSONObject()) }
    val head = info.optString("head").ifBlank { "🔍 查岗线索：${info.optString("item")}" }
    val payId = info.optString("payId")
    val foot = if (payId.isBlank()) {
        info.optString("foot").ifBlank { "来源：${info.optString("area")}" }
    } else {
        payStatus(payId)
    }
    val meta = info.optString("meta")
    val postId = info.optString("postId")
    val record = info.optJSONArray("record")
    val style = LocalPageTemplate.current.card(CardKind.SHARE)
    val shape = style.corner(18)
    val answered = payId.isNotBlank() && (foot.startsWith("✅") || foot.startsWith("✖"))
    val normalFill = style.fill?.current() ?: colors.surface
    val fill = if (answered) style.doneFill?.current() ?: normalFill else normalFill
    val templateText = style.text?.current()
    val mainText = templateText ?: colors.onSurface
    val subText = templateText?.copy(alpha = 0.7f) ?: colors.onSurfaceVariant
    var opened by remember(m.extra) { mutableStateOf(false) }
    var reading by remember(m.extra) { mutableStateOf(false) }
    var space by remember(m.extra) { mutableStateOf(false) }
    // 帖子、聊天记录或情侣空间打开时固定住这条消息，聊天来了新回复也不会把打开的页面关掉
    val pinnable = LocalPinnableContainer.current
    DisposableEffect(opened, reading, space, pinnable) {
        val handle = if (opened || reading || space) pinnable?.pin() else null
        onDispose { handle?.release() }
    }
    Row(
        Modifier.width(232.dp).height(IntrinsicSize.Min).clip(shape).background(fill)
            .then(style.borderModifier(shape))
            .combinedClickable(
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
    ) {
        if (info.optBoolean("book")) Box(Modifier.width(10.dp).fillMaxHeight().background(colors.primary))
        Column(Modifier.weight(1f)) {
            Text(
                head,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = mainText,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
            if (meta.isNotBlank()) {
                Text(meta, fontSize = 12.sp, color = subText, modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp))
            }
            HorizontalDivider(color = colors.outlineVariant)
            Text(
                info.optString("content", m.content),
                fontSize = 15.sp,
                lineHeight = 21.sp,
                color = mainText,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
            HorizontalDivider(color = colors.outlineVariant)
            Text(
                foot,
                fontSize = 12.sp,
                color = subText,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
    if (opened) ForumPostOverlay(postId) { opened = false }
    if (reading && record != null) ChatRecordReader(head, record) { reading = false }
    if (space) {
        Dialog(onDismissRequest = { space = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = colors.background) { LoversScreen() }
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
