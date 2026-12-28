package com.baiyu.phone.ui.chat

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 网页版给“文字描述的照片”用的占位图。 */
internal const val DESCRIBED_PHOTO = "https://i.postimg.cc/KYr2qRCK/1.jpg"

/** 网页版语音条：五根跳动的声波和时长，点开在下面显示文字。 */
@Composable
internal fun VoiceBar(text: String, open: Boolean, color: Color, mine: Boolean) {
    val size = LocalChatLook.current.fontSize
    val seconds = Math.round(text.length / 5f).coerceAtLeast(1)
    val duration = "0:%02d''".format(seconds)
    val label: @Composable () -> Unit = {
        Text(duration, color = color, fontSize = size.sp, fontWeight = FontWeight.Medium)
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (mine) label()
            Wave(color)
            if (!mine) label()
        }
        if (open) {
            Text(
                text,
                color = color,
                fontSize = 14.sp,
                lineHeight = 22.sp,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(color.copy(alpha = 0.06f))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun Wave(color: Color) {
    val transition = rememberInfiniteTransition(label = "wave")
    Row(
        Modifier.padding(horizontal = 10.dp).width(40.dp).height(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        repeat(5) { i ->
            val height by transition.animateFloat(
                initialValue = 2f,
                targetValue = 10f,
                animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse, StartOffset(i * 200)),
                label = "bar"
            )
            Box(Modifier.width(3.dp).height(height.dp).clip(RoundedCornerShape(2.dp)).background(color))
        }
    }
}
