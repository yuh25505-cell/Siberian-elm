package com.baiyu.phone.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 当前是不是夜间（跟着软件自己的日夜间设置走，不看手机系统）。 */
@Composable
fun isNightLook(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** 网页版顶栏的底色：日间 rgba(247,247,247,0.8)，夜间深灰。 */
@Composable
fun webHeaderBg(): Color = if (isNightLook()) Color(0xCC1C1C1E) else Color(0xCCF7F7F7)

/** 网页版底部导航的底色。 */
@Composable
fun webNavBg(): Color = if (isNightLook()) Color(0xD91C1C1E) else Color(0xE6F7F7F7)

/** 顶栏里 40 大小的圆形点击区。 */
@Composable
fun HeaderIconButton(onClick: () -> Unit, size: Dp = 40.dp, content: @Composable () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** 顶栏左边的 ‹ 返回键，和网页版一样的蓝色。 */
@Composable
fun HeaderBack(onClick: () -> Unit) {
    HeaderIconButton(onClick) {
        Text("‹", fontSize = 28.sp, color = MaterialTheme.colorScheme.primary)
    }
}

/** 按网页版 24×24 图标的路径画线条图标；fillColor 不为空时先填色再描边。 */
@Composable
fun StrokeIcon(
    paths: List<String>,
    iconSize: Dp,
    color: Color,
    strokeWidth: Float = 2f,
    fillColor: Color? = null
) {
    val parsed = remember(paths) { paths.map { PathParser().parsePathString(it).toPath() } }
    Canvas(Modifier.size(iconSize)) {
        scale(size.width / 24f, pivot = Offset.Zero) {
            parsed.forEach { p ->
                if (fillColor != null) drawPath(p, fillColor)
                drawPath(p, color, style = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}
