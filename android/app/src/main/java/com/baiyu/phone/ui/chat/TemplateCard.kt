package com.baiyu.phone.ui.chat

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
