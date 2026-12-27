package com.baiyu.phone.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 网页版的线条小图标（24×24 的路径数据），点一下触发。 */
@Composable
fun WebIcon(path: String, label: String, tint: Color, size: Dp = 20.dp, onClick: () -> Unit) {
    val shape = remember(path) { PathParser().parsePathString(path).toPath() }
    Box(Modifier.clickable(onClick = onClick).padding(6.dp).semantics { contentDescription = label }) {
        Canvas(Modifier.size(size)) {
            val k = this.size.width / 24f
            scale(k, k, pivot = Offset.Zero) {
                drawPath(shape, tint, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}
