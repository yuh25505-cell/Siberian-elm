package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.domain.template.CardKind

/** 情侣空间解除卡片：左边碎心，右边“情侣空间已解除”。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DisconnectCard(m: MessageEntity, onTap: () -> Unit, onLongPress: () -> Unit) {
    val dark = webDark()
    val web = webCardColors()
    val style = LocalPageTemplate.current.card(CardKind.INVITE)
    val shape = style.corner(12)
    val custom = style.fill?.current()
    val colors = if (dark) listOf(Color(0xFF495057), Color(0xFF343A40)) else listOf(Color(0xFFF5F7FA), Color(0xFFE9ECEF))
    val fill: Brush = if (custom != null) SolidColor(custom) else Brush.linearGradient(colors)
    val text = style.text?.current()
    Row(
        Modifier
            .width(220.dp)
            .cardFrame(style, shape, fill, if (dark) Color(0xFF6C757D) else Color(0xFFCED4DA))
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .padding(15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        Text("💔", fontSize = 32.sp)
        Text("情侣空间已解除", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = text ?: web.title)
    }
}
