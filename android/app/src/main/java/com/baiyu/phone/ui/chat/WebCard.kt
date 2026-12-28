package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.domain.template.CardStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 软件现在是不是夜间（跟随系统和手动切换都算）。 */
@Composable
internal fun webDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** 网页版白色卡片的几种颜色，夜间换成深色。 */
internal class WebCardColors(val card: Color, val line: Color, val title: Color, val sub: Color)

@Composable
internal fun webCardColors(): WebCardColors = if (webDark()) {
    WebCardColors(Color(0xFF2C2C2E), Color(0xFF3A3A3C), Color(0xFFF2F2F7), Color(0xFF98989F))
} else {
    WebCardColors(Color.White, Color(0xFFE0E0E0), Color(0xFF1F1F1F), Color(0xFF8A8A8A))
}

/** 卡片外形：模板写了边框就用模板的，没写就用网页版的细边。 */
@Composable
internal fun Modifier.cardFrame(style: CardStyle, shape: Shape, fill: Brush, line: Color? = null): Modifier {
    val edge = when {
        (style.borderWidth ?: 0) > 0 -> style.borderModifier(shape)
        line != null -> Modifier.border(1.dp, line, shape)
        else -> Modifier
    }
    return this.clip(shape).background(fill).then(edge)
}

@Composable
internal fun rememberCharName(cid: String): String {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val name by produceState("Ta", cid) {
        app.db.characterDao().get(cid)?.let { value = it.name }
    }
    return name
}

/** 卡片消息的一整行：头像、群里的名字、卡片、时间。 */
@Composable
internal fun CardRow(
    m: MessageEntity,
    speaker: Speaker?,
    myName: String,
    content: @Composable () -> Unit
) {
    val isUser = m.role == "user"
    val time = remember(m.createdAt) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(m.createdAt)) }
    val timeLabel: @Composable () -> Unit = {
        Text(time, fontSize = 11.sp, color = Color(0xFF999999), maxLines = 1, modifier = Modifier.padding(bottom = 5.dp))
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isUser) {
            BubbleAvatar(m, speaker, myName)
            Spacer(Modifier.width(8.dp))
        }
        Column(
            modifier = Modifier.weight(1f, fill = false),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
        ) {
            if (speaker != null && !isUser) {
                Text(
                    text = speaker.name,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                )
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isUser) timeLabel()
                content()
                if (!isUser) timeLabel()
            }
        }
        if (isUser) {
            Spacer(Modifier.width(8.dp))
            BubbleAvatar(m, speaker, myName)
        }
    }
}
