package com.baiyu.phone.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 小剧场的主色：幕布琥珀色。日间夜间都用它，底色跟随系统主题。 */
internal val Amber = Color(0xFFFF9F0A)

/** 页面顶部一行：左右各一个文字按钮，中间是标题。小剧场自己的样子，不用共用顶部栏。 */
@Composable
internal fun StudioHeader(
    title: String,
    left: String? = null,
    onLeft: () -> Unit = {},
    right: List<Pair<String, () -> Unit>> = emptyList(),
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (left != null) {
            Text(left, color = Amber, fontSize = 17.sp, modifier = Modifier.clickable { onLeft() }.padding(end = 14.dp))
        }
        Text(
            title,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = if (left == null) 30.sp else 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        right.forEach { (label, click) ->
            Text(
                label,
                color = Amber,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { click() }.padding(start = 16.dp),
            )
        }
    }
}

/** 一块带名字的输入区。 */
@Composable
internal fun StudioField(label: String, value: String, minLines: Int = 1, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).padding(14.dp)) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                minLines = minLines,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, lineHeight = 23.sp),
                cursorBrush = SolidColor(Amber),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** 整行宽的圆角按钮。 */
@Composable
internal fun StudioButton(text: String, filled: Boolean = true, danger: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val base = if (danger) MaterialTheme.colorScheme.error else Amber
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (filled) base else base.copy(alpha = 0.14f))
            .clickable(enabled = enabled) { onClick() }
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (filled) Color.White else base,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
