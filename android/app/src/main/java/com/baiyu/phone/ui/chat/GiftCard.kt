package com.baiyu.phone.ui.chat

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.data.taobao.TaobaoStore

/** 角色送的礼物、点的外卖，在聊天里用专属卡片显示（数据还是存成链接卡片）。 */
internal fun isGiftCard(l: ShareLink) =
    (l.source == "桃宝" && l.title.startsWith("🎁")) || (l.source == "外卖" && l.title.startsWith("🛵"))

@Composable
internal fun GiftCardBody(l: ShareLink) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val lines = l.description.split("\n")
    val first = lines.getOrElse(0) { "" }
    val price = lines.getOrElse(1) { "" }
    val greeting = lines.drop(2).joinToString("\n").trim()
    val food = l.source == "外卖"
    val name = if (food) first.substringBefore("｜") else first.removeSuffix(" x1")
    val shop = if (food) first.substringAfter("｜", "") else "数量 1"
    val image = remember(l) {
        val state = TaobaoStore.get(context).value.value
        if (food) state.foods.firstOrNull { it.name == name }?.image else state.products.firstOrNull { it.name == name }?.image
    }
    Column(Modifier.width(230.dp)) {
        Text(l.title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        if (greeting.isNotEmpty()) {
            Text(greeting, color = colors.onSurfaceVariant, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!image.isNullOrBlank()) {
                AsyncImage(
                    model = image,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(name, color = colors.onSurface, fontSize = 16.sp)
                Text(shop, color = colors.onSurfaceVariant, fontSize = 12.sp)
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text(
            price,
            color = colors.primary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.End)
        )
    }
}
