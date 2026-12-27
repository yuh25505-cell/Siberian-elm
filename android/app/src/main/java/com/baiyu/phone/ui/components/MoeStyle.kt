package com.baiyu.phone.ui.components

import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 记下卡片所在的窗口：弹窗是另一个窗口，里面不会跟着变成卡片样式。 */
val LocalMoeView = compositionLocalOf<View?> { null }

@Composable
fun inMoe(): Boolean {
    val view = LocalMoeView.current
    return view != null && view === LocalView.current
}

/** 跟着软件当前的日间/夜间走，跟随系统开或关都一样。 */
@Composable
fun isDarkLook(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** 网页版聊天设置里的分组卡片。 */
@Composable
fun MoeCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val dark = isDarkLook()
    val shape = RoundedCornerShape(20.dp)
    val accent = MaterialTheme.colorScheme.primary
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(if (dark) 0.dp else 3.dp, shape)
            .background(if (dark) Color(0xFF252525) else Color.White, shape)
            .border(1.dp, if (dark) Color(0xFF333333) else Color.White, shape)
            .padding(18.dp)
    ) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = accent)
        Canvas(Modifier.fillMaxWidth().padding(top = 10.dp).height(2.dp)) {
            drawLine(
                color = accent.copy(alpha = 0.18f),
                start = Offset(0f, size.height / 2),
                end = Offset(size.width, size.height / 2),
                strokeWidth = size.height,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
            )
        }
        Spacer(Modifier.height(8.dp))
        CompositionLocalProvider(LocalMoeView provides LocalView.current) {
            content()
        }
    }
}

@Composable
private fun MoeLabel(label: String) {
    Text(
        label,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun moeBox(): Modifier {
    val dark = isDarkLook()
    val shape = RoundedCornerShape(10.dp)
    return Modifier
        .fillMaxWidth()
        .background(if (dark) Color(0xFF333333) else Color.White, shape)
        .border(1.dp, if (dark) Color(0xFF444444) else Color(0xFFE0E0E0), shape)
}

@Composable
fun MoeInput(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    secret: Boolean = false,
    minLines: Int = 1,
    onChange: (String) -> Unit
) {
    Column(modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        if (label.isNotEmpty()) MoeLabel(label)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = minLines == 1,
            minLines = minLines,
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = moeBox().padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

@Composable
fun MoeSelect(label: String, value: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        MoeLabel(label)
        Row(
            moeBox().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(value, fontSize = 15.sp, maxLines = 1, modifier = Modifier.weight(1f))
            Text("▾", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun MoeButton(
    text: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val dark = isDarkLook()
    val shape = RoundedCornerShape(14.dp)
    val accent = MaterialTheme.colorScheme.primary
    val fill = when {
        danger -> if (dark) Color(0xFF3A2224) else Color(0xFFFFF5F5)
        else -> if (dark) Color(0xFF2C2C2C) else Color.White
    }
    val line = when {
        danger -> if (dark) Color(0xFF6B3238) else Color(0xFFFFCDD2)
        else -> accent
    }
    Box(
        modifier
            .padding(vertical = 4.dp)
            .heightIn(min = 40.dp)
            .background(fill, shape)
            .border(1.dp, line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (danger) Color(0xFFE53935) else accent
        )
    }
}

/** 网页版里的单选小圆块。 */
@Composable
fun MoeChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val dark = isDarkLook()
    val shape = RoundedCornerShape(12.dp)
    val accent = MaterialTheme.colorScheme.primary
    val idle = if (dark) Color(0xFF444444) else Color(0xFFE0E0E0)
    Text(
        text,
        fontSize = 13.sp,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .background(if (selected) accent else Color.Transparent, shape)
            .border(1.dp, if (selected) accent else idle, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}
