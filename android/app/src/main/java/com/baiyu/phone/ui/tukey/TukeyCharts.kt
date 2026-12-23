package com.baiyu.phone.ui.tukey

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private val PieColors = listOf(
    0xFFFF6384, 0xFF36A2EB, 0xFFFFCE56, 0xFF4BC0C0, 0xFF9966FF, 0xFFFF9F40, 0xFFC9CBCF
).map { Color(it) }

/** 支出分类占比：左边饼图，右边每个分类的颜色和金额。 */
@Composable
internal fun TukeyPieChart(data: List<Pair<String, Double>>) {
    val total = data.sumOf { it.second }
    if (total <= 0.0) {
        Text("这个月还没有支出", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(150.dp)) {
            var start = -90f
            data.forEachIndexed { i, item ->
                val sweep = (item.second / total * 360.0).toFloat()
                drawArc(
                    color = PieColors[i % PieColors.size],
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = true
                )
                start += sweep
            }
        }
        Column(Modifier.padding(start = 16.dp)) {
            data.forEachIndexed { i, item ->
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(PieColors[i % PieColors.size], CircleShape))
                    Text("${item.first}  ${money(item.second)}", fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

private fun axisNumber(v: Double): String =
    String.format(Locale.US, if (v >= 100) "%.0f" else "%.1f", v)

/** 每日支出折线图：横轴是这个月的第几天，竖轴从 0 开始。 */
@Composable
internal fun TukeyLineChart(values: List<Double>) {
    val maxV = (values.maxOrNull() ?: 0.0).let { if (it <= 0.0) 1.0 else it }
    val lineColor = Color(0xFFF44336)
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(Modifier.fillMaxWidth().height(190.dp)) {
        val n = values.size
        if (n == 0) return@Canvas
        val left = 46.dp.toPx()
        val right = 8.dp.toPx()
        val top = 8.dp.toPx()
        val bottom = 22.dp.toPx()
        val w = size.width - left - right
        val h = size.height - top - bottom
        val paint = android.graphics.Paint().apply {
            color = textColor.toArgb()
            textSize = 10.sp.toPx()
            isAntiAlias = true
        }

        for (i in 0..4) {
            val y = top + h * i / 4f
            drawLine(gridColor, Offset(left, y), Offset(size.width - right, y), strokeWidth = 1f)
            val label = "¥" + axisNumber(maxV * (4 - i) / 4.0)
            drawContext.canvas.nativeCanvas.drawText(label, 0f, y + 4.dp.toPx(), paint)
        }

        fun px(i: Int): Float = left + if (n <= 1) 0f else w * i / (n - 1)
        fun py(v: Double): Float = top + h - (h * (v / maxV)).toFloat()

        val line = Path()
        values.forEachIndexed { i, v ->
            if (i == 0) line.moveTo(px(i), py(v)) else line.lineTo(px(i), py(v))
        }
        val fill = Path()
        fill.addPath(line)
        fill.lineTo(px(n - 1), top + h)
        fill.lineTo(px(0), top + h)
        fill.close()
        drawPath(fill, lineColor.copy(alpha = 0.2f))
        drawPath(line, lineColor, style = Stroke(width = 2.dp.toPx()))

        for (i in 0 until n) {
            val day = i + 1
            if (day == 1 || day % 5 == 0) {
                drawContext.canvas.nativeCanvas.drawText(day.toString(), px(i) - 4.dp.toPx(), size.height - 4.dp.toPx(), paint)
            }
        }
    }
}
