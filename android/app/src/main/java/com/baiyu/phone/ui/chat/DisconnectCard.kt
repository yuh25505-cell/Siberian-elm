package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.domain.template.CardKind

/** 情侣空间解除卡片：一颗碎掉的心和“情侣空间已解除”。我解除的靠右，对方解除的靠左。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DisconnectCard(m: MessageEntity, onTap: () -> Unit, onLongPress: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val mine = m.role == "user"
    val style = LocalPageTemplate.current.card(CardKind.INVITE)
    val shape = style.corner(20)
    val fill = style.fill?.current() ?: colors.surface
    val text = style.text?.current()
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Column(
            Modifier.width(220.dp).clip(shape).background(fill).then(style.borderModifier(shape))
                .combinedClickable(onClick = onTap, onLongClick = onLongPress).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("💔", fontSize = 30.sp)
            Text("情侣空间已解除", fontWeight = FontWeight.SemiBold, color = text ?: colors.onSurface)
        }
    }
}
