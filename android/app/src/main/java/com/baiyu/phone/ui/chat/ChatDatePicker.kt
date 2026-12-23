package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** 苹果样式的日历，选中后返回 yyyy-MM-dd；清除返回空字符串。 */
@Composable
internal fun ChatDatePicker(selected: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val format = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    var month by remember {
        mutableStateOf(Calendar.getInstance().apply {
            runCatching { format.parse(selected) }.getOrNull()?.let { time = it }
            set(Calendar.DAY_OF_MONTH, 1)
        })
    }
    fun shift(n: Int) {
        month = (month.clone() as Calendar).apply { add(Calendar.MONTH, n) }
    }
    val lead = month.get(Calendar.DAY_OF_WEEK) - 1
    val days = month.getActualMaximum(Calendar.DAY_OF_MONTH)
    val colors = MaterialTheme.colorScheme

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(14.dp), color = colors.surface) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${month.get(Calendar.YEAR)}年${month.get(Calendar.MONTH) + 1}月",
                        fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface,
                        modifier = Modifier.weight(1f).padding(start = 8.dp)
                    )
                    TextButton(onClick = { shift(-1) }) { Text("‹", fontSize = 26.sp) }
                    TextButton(onClick = { shift(1) }) { Text("›", fontSize = 26.sp) }
                }
                Row {
                    listOf("日", "一", "二", "三", "四", "五", "六").forEach {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(it, fontSize = 13.sp, color = colors.onSurfaceVariant)
                        }
                    }
                }
                for (week in 0 until 6) {
                    Row {
                        for (column in 0 until 7) {
                            val day = week * 7 + column - lead + 1
                            val value = if (day in 1..days) {
                                format.format((month.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }.time)
                            } else {
                                ""
                            }
                            val on = value.isNotEmpty() && value == selected
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).padding(2.dp).clip(CircleShape)
                                    .background(if (on) colors.primary else Color.Transparent)
                                    .clickable(enabled = value.isNotEmpty()) { onPick(value) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (value.isNotEmpty()) {
                                    Text("$day", fontSize = 17.sp, color = if (on) colors.onPrimary else colors.onSurface)
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { onPick("") }) { Text("清除", fontSize = 17.sp) }
                    TextButton(onClick = onDismiss) { Text("取消", fontSize = 17.sp) }
                }
            }
        }
    }
}
