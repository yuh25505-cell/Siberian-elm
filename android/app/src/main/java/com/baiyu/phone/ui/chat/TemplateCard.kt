package com.baiyu.phone.ui.chat

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.baiyu.phone.domain.template.CardStyle

/** 卡片圆角：模板没写就用原来的。 */
fun CardStyle.corner(default: Int): RoundedCornerShape = RoundedCornerShape((radius ?: default).dp)

/** 模板写了边框宽才画边框。 */
@Composable
fun CardStyle.borderModifier(shape: Shape): Modifier {
    val width = borderWidth ?: 0
    if (width == 0) return Modifier
    val color = borderColor?.current() ?: MaterialTheme.colorScheme.outlineVariant
    return Modifier.border(width.dp, color, shape)
}

/** 模板给卡片写了字色时，让里面用系统颜色的文字跟着换。 */
@Composable
fun CardText(color: Color?, content: @Composable () -> Unit) {
    if (color == null) {
        content()
        return
    }
    val scheme = MaterialTheme.colorScheme.copy(
        onSurface = color,
        onSurfaceVariant = color.copy(alpha = 0.7f),
        outlineVariant = color.copy(alpha = 0.25f)
    )
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, content = content)
}
