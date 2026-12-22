package com.baiyu.phone.ui.lovers

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.lovers.Share
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

private fun icon(kind: String) = when (kind) {
    "movie" -> "🎬"
    "book" -> "📖"
    "game" -> "🎮"
    else -> "🎵"
}

/** 对方分享的东西：两列卡片墙，点开看详情，长按删除。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShareWall(shares: List<Share>, onDelete: (Share) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var viewing by remember { mutableStateOf<Share?>(null) }
    if (shares.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
            Text("还没有分享", color = colors.onSurfaceVariant)
        }
    } else LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 40.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(shares, key = { it.id }) { s ->
            Column(
                Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(22.dp)).background(colors.surface)
                    .combinedClickable(onClick = { viewing = s }, onLongClick = { onDelete(s) }).padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(icon(s.kind), fontSize = 34.sp)
                Column {
                    Text(s.title, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (s.kind == "song" && s.summary.isNotBlank()) {
                        Text(s.summary, fontSize = 12.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    viewing?.let { s ->
        AppleDialog(
            title = "${icon(s.kind)} ${s.title}",
            message = listOf(s.summary, s.thoughts).filter { it.isNotBlank() }.joinToString("\n\n").ifBlank { null },
            onDismiss = { viewing = null },
            actions = listOf(AppleAction("关闭", AppleAction.Style.Bold) { viewing = null })
        )
    }
}
