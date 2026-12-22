package com.baiyu.phone.ui.favorite

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.baiyu.phone.data.favorite.FavoriteStore

private val Blue = Color(0xFF007AFF)
private val Red = Color(0xFFFF3B30)

@Composable
fun FavoritesScreen() {
    val context = LocalContext.current
    val store = remember { FavoriteStore.get(context) }
    val all by store.items.collectAsState()
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirm by remember { mutableStateOf(false) }
    val shown = all.filter { it.text.contains(query, true) || it.author.contains(query, true) }
    val colors = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.Bottom) {
            Text("收藏", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, modifier = Modifier.weight(1f))
            Text(if (editing) "完成" else "编辑", color = Blue, fontSize = 17.sp,
                modifier = Modifier.clickable { editing = !editing; selected = emptySet() }.padding(8.dp))
        }
        BasicTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
            cursorBrush = SolidColor(Blue),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(colors.surfaceVariant).padding(12.dp),
            decorationBox = { field ->
                Box { if (query.isEmpty()) Text("搜索", color = colors.onSurfaceVariant); field() }
            }
        )
        if (shown.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(if (query.isEmpty()) "暂无收藏" else "无结果", color = colors.onSurfaceVariant)
            }
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(shown, key = { it.id }) { item ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.surface)
                            .clickable(enabled = editing) {
                                selected = if (item.id in selected) selected - item.id else selected + item.id
                            }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (editing) Text(if (item.id in selected) "●" else "○", color = Blue, fontSize = 22.sp, modifier = Modifier.padding(end = 12.dp))
                        Column {
                            Text(item.author, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                            Text(item.text, color = colors.onSurface, modifier = Modifier.padding(vertical = 6.dp))
                            Text(item.source, fontSize = 12.sp, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (editing && selected.isNotEmpty()) {
            Text("删除 (${selected.size})", color = Red, fontSize = 17.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).navigationBarsPadding().clickable { confirm = true }.padding(14.dp))
        }
    }

    if (confirm) Dialog(onDismissRequest = { confirm = false }) {
        Column(Modifier.width(270.dp).clip(RoundedCornerShape(14.dp)).background(colors.surface), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("删除所选收藏？", fontWeight = FontWeight.SemiBold, color = colors.onSurface, modifier = Modifier.padding(20.dp))
            Row(Modifier.fillMaxWidth()) {
                Box(Modifier.weight(1f).clickable { confirm = false }.padding(12.dp), contentAlignment = Alignment.Center) {
                    Text("取消", color = Blue, fontSize = 17.sp)
                }
                Box(Modifier.weight(1f).clickable { store.remove(selected); selected = emptySet(); confirm = false }.padding(12.dp), contentAlignment = Alignment.Center) {
                    Text("删除", color = Red, fontSize = 17.sp)
                }
            }
        }
    }
}
