package com.baiyu.phone.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.StickerCategoryEntity
import com.baiyu.phone.data.entity.StickerEntity
import com.baiyu.phone.ui.components.CategoryChips
import com.baiyu.phone.ui.components.StickerImage

/** 聊天输入框下面的表情面板：顶部是分类，下面是格子，点一个就发出去。 */
@Composable
fun StickerPanel(
    stickers: List<StickerEntity>,
    categories: List<StickerCategoryEntity>,
    onPick: (StickerEntity) -> Unit,
    onManage: () -> Unit
) {
    val tabs = categories.map { it.id to it.name } + ("" to "未分类")
    var sel by remember { mutableStateOf<String?>(null) }
    val current = sel?.takeIf { s -> tabs.any { it.first == s } } ?: tabs.first().first
    val shown = stickers.filter { it.categoryId == current }

    Column(Modifier.fillMaxWidth().height(260.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryChips(
                tabs = tabs,
                current = current,
                onSelect = { sel = it },
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onManage) { Text("管理", fontSize = 16.sp) }
        }
        if (shown.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = "还没有表情",
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(shown, key = { it.id }) { s ->
                    Column(
                        modifier = Modifier.clickable { onPick(s) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        StickerImage(s.source, 64.dp, Modifier.clip(RoundedCornerShape(10.dp)))
                        Text(
                            text = s.name,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
