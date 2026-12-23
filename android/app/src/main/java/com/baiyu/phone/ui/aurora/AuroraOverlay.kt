package com.baiyu.phone.ui.aurora

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 漫游小窗：浮在所有页面上面，可以拖动和缩放，边看边聊。 */
@Composable
fun AuroraOverlay() {
    val show = AuroraSession.show ?: return
    key(show.key) { AuroraWindow(show) }
}

@Composable
private fun AuroraWindow(show: AuroraShow) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()) {
        val screenW = maxWidth
        val screenH = maxHeight
        val density = LocalDensity.current
        var w by remember { mutableStateOf(minOf(320.dp, screenW - 16.dp)) }
        var h by remember { mutableStateOf(minOf(400.dp, screenH - 120.dp).coerceAtLeast(220.dp)) }
        var x by remember { mutableStateOf((screenW - w) / 2) }
        var y by remember { mutableStateOf(60.dp) }
        var fontSize by remember { mutableStateOf(16) }
        var bookId by remember { mutableStateOf(show.bookId) }
        var novel by remember { mutableStateOf("") }

        Column(
            Modifier.offset(x, y).size(w, h)
                .shadow(18.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface)
        ) {
            Row(
                Modifier.fillMaxWidth().height(42.dp).pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        with(density) {
                            x = (x + drag.x.toDp()).coerceIn(80.dp - w, screenW - 80.dp)
                            y = (y + drag.y.toDp()).coerceIn(0.dp, screenH - 42.dp)
                        }
                    }
                }.padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    show.title,
                    color = colors.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (show.mode == AuroraMode.TEXT) {
                    HeaderButton("A-") { fontSize = (fontSize - 2).coerceAtLeast(12) }
                    HeaderButton("A+") { fontSize = (fontSize + 2).coerceAtMost(30) }
                    if (bookId == null && novel.isNotBlank()) {
                        val store = com.baiyu.phone.data.aurora.AuroraStore.get(androidx.compose.ui.platform.LocalContext.current)
                        HeaderButton("存入书架") { bookId = store.add(show.title, novel) }
                    }
                }
                HeaderButton("关闭") { AuroraSession.close() }
            }
            HorizontalDivider()
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (show.mode == AuroraMode.TEXT) {
                    NovelReader(show, bookId, fontSize) { novel = it }
                } else {
                    MediaView(show)
                }
                Box(
                    Modifier.align(Alignment.BottomEnd).size(28.dp).pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            with(density) {
                                w = (w + drag.x.toDp()).coerceIn(220.dp, screenW)
                                h = (h + drag.y.toDp()).coerceIn(180.dp, screenH)
                            }
                        }
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Text("◢", color = colors.onSurfaceVariant, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun HeaderButton(text: String, onClick: () -> Unit) {
    Text(
        text,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 14.sp,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp)
    )
}
