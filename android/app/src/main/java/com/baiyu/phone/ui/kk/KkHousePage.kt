package com.baiyu.phone.ui.kk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.kk.KkArea
import com.baiyu.phone.data.kk.KkHouse
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

private fun roomIcon(name: String) = when {
    "客厅" in name -> "🛋️"
    "卧" in name -> "🛏️"
    "厨" in name -> "🍳"
    "书房" in name -> "📚"
    "阳台" in name || "花园" in name -> "🌿"
    "地下" in name -> "🕯️"
    "浴" in name || "卫" in name -> "🛁"
    "衣" in name -> "👔"
    else -> "🚪"
}

/** 房子总览：像一张户型图，第一个房间占一整行，其余两两并排。 */
@Composable
internal fun KkHousePage(vm: KkViewModel, house: KkHouse) {
    var resetAsk by remember { mutableStateOf(false) }
    var computerAsk by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        KkHeader("${vm.who?.name.orEmpty()}的家") {
            KkPill("继续翻找") { vm.searchMore() }
            KkPill("重置") { resetAsk = true }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(span = { GridItemSpan(2) }) {
                Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Text("📍 ${house.location}", color = MaterialTheme.colorScheme.onBackground, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text(
                        house.description,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            itemsIndexed(house.areas, span = { i, _ -> GridItemSpan(if (i == 0 || (i == house.areas.lastIndex && i % 2 == 1)) 2 else 1) }) { _, a ->
                Room(a) {
                    vm.areaName = a.name
                    vm.page = "area"
                }
            }
        }
    }

    if (resetAsk) {
        AppleDialog(
            title = "重新生成这个家？",
            actions = listOf(
                AppleAction("取消") { resetAsk = false },
                AppleAction("重新生成", AppleAction.Style.Destructive) {
                    resetAsk = false
                    computerAsk = true
                },
            ),
            onDismiss = { resetAsk = false },
        )
    }
    if (computerAsk) {
        fun go(withComputer: Boolean) {
            computerAsk = false
            vm.who?.let { vm.generate(it, withComputer, again = true) }
        }
        AppleDialog(
            title = "是否生成电脑内容？",
            actions = listOf(
                AppleAction("不需要") { go(false) },
                AppleAction("必须生成", AppleAction.Style.Bold) { go(true) },
            ),
            onDismiss = { computerAsk = false },
        )
    }
}

@Composable
private fun Room(a: KkArea, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier.fillMaxWidth().height(128.dp).clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(2.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable { onClick() }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(roomIcon(a.name), fontSize = 34.sp)
        Text(a.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
