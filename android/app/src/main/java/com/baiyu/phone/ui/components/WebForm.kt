package com.baiyu.phone.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 网页版弹窗里的表单零件：小标题、细边框输入框、整行按钮、删除一项的圆按钮、提示框。 */
@Composable
fun WebLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(bottom = 8.dp)
    )
}

@Composable
fun WebField(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    lines: Int = 1,
    type: KeyboardType = KeyboardType.Text
) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = lines == 1,
        minLines = lines,
        maxLines = if (lines == 1) 1 else 6,
        keyboardOptions = KeyboardOptions(keyboardType = type),
        textStyle = TextStyle(fontSize = 16.sp, color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                Modifier.border(1.dp, colors.outlineVariant, RoundedCornerShape(8.dp)).padding(12.dp)
            ) {
                if (value.isEmpty()) Text(hint, fontSize = 16.sp, color = colors.onSurfaceVariant)
                inner()
            }
        }
    )
}

@Composable
fun WebFormButton(text: String, secondary: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    val back = when {
        !secondary -> colors.primary
        isDarkLook() -> Color(0xFF3A3A3C)
        else -> Color(0xFFF0F0F0)
    }
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(back)
            .border(1.dp, if (secondary) colors.outlineVariant else back, shape)
            .clickable(onClick = onClick)
            .padding(15.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (secondary) colors.onSurface else Color.White
        )
    }
}

@Composable
fun WebRemoveButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(28.dp).clip(CircleShape).background(Color(0xFFFF3B30)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text("-", fontSize = 18.sp, color = Color.White)
    }
}

@Composable
fun WebAlert(message: String, onClose: () -> Unit) {
    AppleDialog(
        title = "提示",
        message = message,
        onDismiss = onClose,
        actions = listOf(AppleAction("好", AppleAction.Style.Bold) { onClose() })
    )
}
