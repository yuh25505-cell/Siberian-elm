package com.baiyu.phone.ui.call

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/** 网页版通话按钮上的图标，线条数据和网页版一样。 */
internal object CallIcon {
    const val HANG_UP = "M13.5 16.5L3 6m18 6l-5.6-5.6a1.2 1.2 0 0 0-1.7 0L3 18.2a1.2 1.2 0 0 0-.3 1.2l1.2 3.6a1.2 1.2 0 0 0 1.2.9h15.6a1.2 1.2 0 0 0 1.2-1.2V7.7a1.2 1.2 0 0 0-.3-1.1z"
    const val ACCEPT = "M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z"
    const val SPEAK = "M12 1a3 3 0 0 0-3 3v8a3 3 0 0 0 6 0V4a3 3 0 0 0-3-3z M19 10v2a7 7 0 0 1-14 0v-2 M12 19L12 23 M8 23L16 23"
    const val JOIN = "M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2 M4.5 7a4 4 0 1 0 8 0a4 4 0 1 0-8 0 M20 8L20 14 M17 11L23 11"
    const val REROLL = "M23 4L23 10L17 10 M20.49 15a9 9 0 1 1-2.12-9.36L23 10"
    const val CAMERA = "M11 4H4a2 2 0 0 0-2 2v10a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-7 M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"
    const val SHRINK = "M4 14L10 14L10 20 M20 10L14 10L14 4"
}

/** 圆形图标按钮。 */
@Composable
internal fun CallCircle(
    icon: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 70.dp,
    iconSize: Dp = 35.dp,
    enabled: Boolean = true,
    fill: Boolean = false,
    onClick: () -> Unit
) {
    val path = remember(icon) { PathParser().parsePathString(icon).toPath() }
    Box(
        modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(CircleShape)
            .background(color)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(iconSize)) {
            val k = this.size.width / 24f
            scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                if (fill) drawPath(path, Color.White)
                drawPath(path, Color.White, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** 通话页是深色底，停在这页时让状态栏的时间电量显示成白色，离开后还原。 */
@Composable
internal fun WhiteStatusIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        val old = bars?.isAppearanceLightStatusBars
        bars?.isAppearanceLightStatusBars = false
        onDispose { if (old != null) bars.isAppearanceLightStatusBars = old }
    }
}
