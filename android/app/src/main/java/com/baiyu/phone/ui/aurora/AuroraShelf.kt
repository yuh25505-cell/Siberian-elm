package com.baiyu.phone.ui.aurora

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.data.aurora.AuroraBook
import com.baiyu.phone.data.aurora.AuroraStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.ScreenTopBar

private val spines = listOf(Color(0xFF8E3B46), Color(0xFF2F5D62), Color(0xFF5B4B8A), Color(0xFF9C6B30), Color(0xFF3E6B3A), Color(0xFF34495E))

/** 木书架：书脊竖着排，点一下接着读，长按拿走。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AuroraShelf(onBack: () -> Unit, onOpened: () -> Unit) {
    val store = AuroraStore.get(LocalContext.current)
    val books by store.books.collectAsState()
    var removing by remember { mutableStateOf<AuroraBook?>(null) }
    val night = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val wall = if (night) Color(0xFF1C140F) else Color(0xFFF3E7D3)
    val plank = if (night) Color(0xFF4A3222) else Color(0xFFB98A5A)
    val rows = books.chunked(6).let { it + List((3 - it.size).coerceAtLeast(0)) { emptyList() } }

    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = wall) {
            Column(Modifier.fillMaxSize()) {
                ScreenTopBar(
                    title = "书架",
                    leading = { TextButton(onClick = onBack) { Text("返回", fontSize = 17.sp) } },
                    trailing = {}
                )
                LazyColumn(Modifier.weight(1f).navigationBarsPadding()) {
                    items(rows) { row ->
                        Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
                            Row(
                                Modifier.fillMaxWidth().height(150.dp).padding(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                row.forEach { book ->
                                    Box(
                                        Modifier.width(44.dp).height((128 + (book.title.length % 4) * 6).dp)
                                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                            .background(spines[(book.title.hashCode() and 0x7fffffff) % spines.size])
                                            .combinedClickable(
                                                onClick = {
                                                    AuroraSession.start(AuroraShow(AuroraMode.TEXT, book.title, bookId = book.id))
                                                    onOpened()
                                                },
                                                onLongClick = { removing = book }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            book.title.take(8).toList().joinToString("\n"),
                                            color = Color(0xFFF7E9C6),
                                            fontSize = 12.sp,
                                            lineHeight = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                            Box(Modifier.fillMaxWidth().height(12.dp).background(plank))
                        }
                    }
                }
            }
        }
    }

    removing?.let { book ->
        AppleDialog(
            title = "移除书籍",
            message = "要把《${book.title}》从书架上拿走吗？",
            actions = listOf(
                AppleAction("取消") { removing = null },
                AppleAction("移除", AppleAction.Style.Destructive) {
                    store.remove(book.id)
                    removing = null
                }
            ),
            onDismiss = { removing = null }
        )
    }
}
