package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.data.entity.MessageEntity
import org.json.JSONObject

/** 我给角色点外卖后聊天里的通知卡片（黄色顶部，和网页版一样）。extra 里是菜名、图片、点餐人、备注。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ElemeCard(m: MessageEntity, onTap: () -> Unit, onLongPress: () -> Unit) {
    val info = runCatching { JSONObject(m.extra) }.getOrDefault(JSONObject())
    val colors = MaterialTheme.colorScheme
    val image = info.optString("image")
    val remark = info.optString("remark")
    Column(
        Modifier.width(240.dp).clip(RoundedCornerShape(12.dp)).background(colors.surface)
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
    ) {
        Row(
            Modifier.fillMaxWidth().background(Color(0xFFFFD100)).padding(horizontal = 15.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("🛵", fontSize = 24.sp)
            Text(
                "一份来自 ${info.optString("sender", "我")} 的外卖",
                color = Color(0xFF333333),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Column(Modifier.padding(15.dp)) {
            if (image.isNotBlank()) {
                AsyncImage(
                    model = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(8.dp))
                )
                Spacer(Modifier.height(10.dp))
            }
            Text(info.optString("food"), color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("你的专属外卖已送达", color = colors.onSurfaceVariant, fontSize = 13.sp)
            if (remark.isNotBlank()) {
                HorizontalDivider(Modifier.padding(top = 12.dp, bottom = 8.dp), color = colors.outlineVariant)
                Text("备注: $remark", color = colors.onSurfaceVariant, fontSize = 13.sp)
            }
        }
    }
}
