package com.baiyu.phone.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

/** 网页版居中提示的灰色底条，夜间换成浅色半透明。 */
@Composable
private fun pillColor(): Color =
    if (webDark()) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.1f)

/** 撤回、拍一拍、系统提示：居中的小圆角灰条。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CenterNotice(text: String, onTap: () -> Unit, onLongPress: () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(pillColor())
                .combinedClickable(onClick = onTap, onLongClick = onLongPress)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

/** 旁白：灰底条，带“📝 旁白”标题，正文靠左。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NarrativeNotice(text: String, onTap: () -> Unit, onLongPress: () -> Unit) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(pillColor())
                .combinedClickable(onClick = onTap, onLongClick = onLongPress)
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text("📝 旁白", color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(text, color = color, fontSize = 12.sp, lineHeight = 18.sp)
        }
    }
}

internal fun isNewDay(a: Long, b: Long): Boolean {
    val x = Calendar.getInstance().apply { timeInMillis = a }
    val y = Calendar.getInstance().apply { timeInMillis = b }
    return x.get(Calendar.YEAR) != y.get(Calendar.YEAR) || x.get(Calendar.DAY_OF_YEAR) != y.get(Calendar.DAY_OF_YEAR)
}

/** 聊天里的日期分隔条：“X月X日 HH:mm”。 */
@Composable
internal fun DateStamp(time: Long) {
    val text = remember(time) {
        val c = Calendar.getInstance().apply { timeInMillis = time }
        "%d月%d日 %02d:%02d".format(
            c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)
        )
    }
    Box(Modifier.fillMaxWidth().padding(bottom = 20.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(pillColor())
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}
