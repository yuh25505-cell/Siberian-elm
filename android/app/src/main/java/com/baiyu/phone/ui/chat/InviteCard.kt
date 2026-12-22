package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.baiyu.phone.ui.lovers.LovePink

/** 情侣空间邀请卡片。我发的靠右，对方发的靠左。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InviteCard(m: MessageEntity, onTap: () -> Unit, onLongPress: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val mine = m.role == "user"
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier.width(220.dp).clip(RoundedCornerShape(20.dp)).background(colors.surface)
                .combinedClickable(onClick = onTap, onLongClick = onLongPress).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("♥", fontSize = 30.sp, color = LovePink)
            Text("情侣空间邀请", fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            val state = when (m.extra) {
                "accepted" -> "已接受"
                "rejected" -> "已拒绝"
                else -> if (mine) "等待回应" else "点击回应"
            }
            Text(state, fontSize = 13.sp, color = colors.onSurfaceVariant)
        }
    }
}
