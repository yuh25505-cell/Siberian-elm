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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.MessageEntity
import org.json.JSONObject

/** 查岗线索卡片。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KkShareCard(m: MessageEntity, onTap: () -> Unit, onLongPress: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val info = remember(m.extra) { runCatching { JSONObject(m.extra) }.getOrDefault(JSONObject()) }
    Column(
        Modifier.width(232.dp).clip(RoundedCornerShape(18.dp)).background(colors.surface)
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
    ) {
        Text(
            "🔍 查岗线索：${info.optString("item")}",
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
        HorizontalDivider(color = colors.outlineVariant)
        Text(
            info.optString("content", m.content),
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = colors.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
        HorizontalDivider(color = colors.outlineVariant)
        Text(
            "来源：${info.optString("area")}",
            fontSize = 12.sp,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}
