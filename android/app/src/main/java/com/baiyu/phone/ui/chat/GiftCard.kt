package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    val web = webCardColors()
    val dark = webDark()
    val context = LocalContext.current
    val lines = l.description.split("\n")
    val first = lines.getOrElse(0) { "" }
    val price = lines.getOrElse(1) { "" }
    val greeting = lines.drop(2).joinToString("\n").trim()
    val food = l.source == "外卖"
    val name = if (food) first.substringBefore("｜") else first.removeSuffix(" x1")
    val shop = if (food) first.substringAfter("｜", "") else ""
    val image = remember(l) {
        val state = TaobaoStore.get(context).value.value
        if (food) state.foods.firstOrNull { it.name == name }?.image else state.products.firstOrNull { it.name == name }?.image
    }
    val headFill = when {
        food -> Color(0xFFFFD100)
        dark -> Color(0xFF1F3A24)
        else -> Color(0xFFE8F5E9)
    }
    val headText = when {
        food -> Color(0xFF333333)
        dark -> Color(0xFF8FD694)
        else -> Color(0xFF2E7D32)
    }
    Column(Modifier.width(230.dp)) {
        Row(
            Modifier.fillMaxWidth().background(headFill).padding(horizontal = 15.dp, vertical = if (food) 10.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(if (food) "🛵" else "🎁", fontSize = 24.sp)
            Text(
                l.title.removePrefix(if (food) "🛵" else "🎁").trim(),
                color = headText,
                fontSize = if (food) 15.sp else 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Column(Modifier.padding(15.dp)) {
            if (!food) {
                Text(
                    greeting.ifEmpty { "这是我为你挑选的礼物，希望你喜欢！" },
                    color = web.title,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
            if (!image.isNullOrBlank()) {
                AsyncImage(
                    model = image,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(8.dp))
                )
                Spacer(Modifier.height(10.dp))
            }
            if (food) {
                Text(name, color = web.title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                if (shop.isNotBlank()) Text("来自: $shop", color = web.sub, fontSize = 13.sp)
            } else {
                Text("商品列表:", color = web.title, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(first, color = web.sub, fontSize = 13.sp)
            }
            if (price.isNotBlank()) {
                Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(1.dp).background(web.line))
                Text(
                    price,
                    color = Color(0xFFFF5722),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.End).padding(top = 10.dp)
                )
            }
            if (food && greeting.isNotEmpty()) {
                Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(1.dp).background(web.line))
                Text(greeting, color = web.sub, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
