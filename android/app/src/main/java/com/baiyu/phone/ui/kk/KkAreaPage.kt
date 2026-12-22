package com.baiyu.phone.ui.kk

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.baiyu.phone.data.kk.KkHouse
import com.baiyu.phone.data.kk.KkItem

private fun isComputer(name: String) = name.lowercase().let { "电脑" in it || "computer" in it || "笔记本" in it }

/** 一个房间：能翻的地方排成一层层抽屉，翻过的变粉色。 */
@Composable
internal fun KkAreaPage(vm: KkViewModel, house: KkHouse) {
    val area = house.areas.firstOrNull { it.name == vm.areaName } ?: return

    fun rummage(item: KkItem) {
        if (isComputer(item.name)) {
            vm.window = ""
            vm.page = "computer"
            return
        }
        vm.opened.add("${area.name}/${item.name}")
        if (item.content.isBlank()) {
            vm.message = "仔细翻了翻，但什么特别的东西都没发现..."
        } else {
            vm.find = KkFind("在“${item.name}”里发现", item.content, area.name, item.name)
        }
    }

    Column(Modifier.fillMaxSize()) {
        KkHeader(area.name)
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    area.description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            items(area.items) { item ->
                val done = "${area.name}/${item.name}" in vm.opened
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (done) KkPink.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface)
                        .clickable { rummage(item) }
                        .padding(vertical = 14.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.width(44.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(KkPink.copy(alpha = 0.6f)))
                    Text(
                        item.name,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
        }
    }
}
