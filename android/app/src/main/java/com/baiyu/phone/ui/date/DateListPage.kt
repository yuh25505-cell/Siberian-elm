package com.baiyu.phone.ui.date

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.date.DateScene

/** 场景列表：两列海报卡片，每张卡一组渐变色和一个大表情，点一下选人邀约，长按删除。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DateListPage(
    scenes: List<DateScene>,
    balance: Double,
    generating: Boolean,
    onPick: (DateScene) -> Unit,
    onDelete: (DateScene) -> Unit,
    onGenerate: () -> Unit,
    onCustom: () -> Unit,
    onHistory: () -> Unit,
) {
    var settings by remember { mutableStateOf(false) }
    if (settings) {
        DateSettingsPage { settings = false }
        return
    }
    val gen: Pair<String, () -> Unit> = if (generating) ("构思中…" to {}) else ("AI策划" to onGenerate)
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        DateHeader("约会大作战", right = listOf("记录" to onHistory, "自拟" to onCustom, gen))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
            Text(
                "钱包 ¥${"%.2f".format(balance)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f),
            )
            Text("设置", color = Rose, fontSize = 15.sp, modifier = Modifier.clickable { settings = true })
        }
        if (scenes.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(top = 60.dp), contentAlignment = Alignment.TopCenter) {
                Text("还没有约会场景，点右上角“AI策划”试试吧", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(scenes, key = { it.id }) { s ->
                    val (a, b) = sceneColors(s.name)
                    Box(
                        Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(22.dp))
                            .background(Brush.verticalGradient(listOf(a, b)))
                            .combinedClickable(onClick = { onPick(s) }, onLongClick = { onDelete(s) }),
                    ) {
                        Text(sceneEmoji(s.name), fontSize = 52.sp, modifier = Modifier.align(Alignment.TopCenter).padding(top = 22.dp))
                        Column(
                            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))))
                                .padding(12.dp),
                        ) {
                            Text(s.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                            Text("¥${s.cost}", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
