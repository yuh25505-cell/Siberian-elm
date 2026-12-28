package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.domain.template.CardKind
import com.baiyu.phone.ui.date.DateSummaryCard
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 聊天里的约会结算卡片：按评级换颜色，点开看整场记录。页面模板的“分享”卡片设置照样生效。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DateChatCard(
    m: MessageEntity,
    info: JSONObject,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    openable: Boolean
) {
    val rating = info.optString("rating")
    val type = info.optString("ratingType")
    var open by remember(m.id) { mutableStateOf(false) }
    val pinnable = LocalPinnableContainer.current
    DisposableEffect(open, pinnable) {
        val handle = if (open) pinnable?.pin() else null
        onDispose { handle?.release() }
    }
    val style = LocalPageTemplate.current.card(CardKind.SHARE)
    val colors = when (type) {
        "romantic" -> listOf(Color(0xFFFF8FAB), Color(0xFFFB6F92))
        "passionate" -> listOf(Color(0xFFFFE082), Color(0xFFFFCA28))
        "perfect" -> listOf(Color(0xFFD1C4E9), Color(0xFFB39DDB))
        else -> if (webDark()) listOf(Color(0xFF3A3A55), Color(0xFF55557A)) else listOf(Color(0xFFB8C6DB), Color(0xFF8E9EAB))
    }
    val custom = style.fill?.current()
    val fill: Brush = if (custom != null) SolidColor(custom) else Brush.linearGradient(colors)
    val fg = style.text?.current() ?: Color.White
    val shadow = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.3f), Offset(0f, 2f), 6f))
    Box(
        Modifier
            .width(220.dp)
            .height(120.dp)
            .cardFrame(style, style.corner(12), fill)
            .combinedClickable(onClick = { if (openable) open = true else onTap() }, onLongClick = onLongPress),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "💖",
            fontSize = 40.sp,
            modifier = Modifier.align(Alignment.TopStart).offset(x = (-10).dp, y = (-10).dp).rotate(-15f).alpha(0.1f)
        )
        Column(
            Modifier.padding(15.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(rating, color = fg, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, style = shadow)
            Text("点击查看详情", color = fg.copy(alpha = 0.8f), fontSize = 12.sp)
        }
    }
    if (open) {
        val app = LocalContext.current.applicationContext as BaiyuApp
        val avatar by produceState("", m.characterId) {
            value = app.db.characterDao().get(m.characterId)?.avatarPath.orEmpty()
        }
        val story = remember(m.extra) {
            val a = info.optJSONArray("story")
            List(a?.length() ?: 0) { a!!.optString(it) }
        }
        val date = remember(m.createdAt) { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(m.createdAt)) }
        DateSummaryCard(
            avatar, info.optString("charName"), info.optString("sceneName"), rating, type, story, date, null
        ) { open = false }
    }
}
