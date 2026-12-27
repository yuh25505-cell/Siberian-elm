package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialogFrame

/** 拍一拍：可以不填后缀，直接拍。 */
@Composable
fun PatDialog(name: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var suffix by remember { mutableStateOf("") }
    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("取消", onClick = onDismiss),
            AppleAction("拍一拍", AppleAction.Style.Bold) { onConfirm(suffix.trim()) }
        )
    ) {
        Text(
            text = "你拍了拍 “$name”",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        DialogField(suffix, { suffix = it }, "后缀（可选）", KeyboardType.Text, Modifier.padding(top = 12.dp))
    }
}

/** 转账：金额必填，备注可不填。金额不对时点“确认转账”没有反应。 */
@Composable
fun TransferDialog(name: String, onConfirm: (Double, String) -> Unit, onDismiss: () -> Unit) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("取消", onClick = onDismiss),
            AppleAction("确认转账", AppleAction.Style.Bold) {
                val v = amount.toDoubleOrNull()
                if (v != null && v >= 0.01) onConfirm(Math.round(v * 100) / 100.0, note.trim())
            }
        )
    ) {
        Text(
            text = "给Ta一个惊喜！",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        val label = MaterialTheme.colorScheme.onSurfaceVariant
        Text("转账金额", fontSize = 13.sp, color = label, modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp))
        DialogField(
            value = amount,
            onChange = { s ->
                if (s.length <= 10 && s.count { it == '.' } <= 1 && s.all { it.isDigit() || it == '.' }) amount = s
            },
            hint = "0.00",
            type = KeyboardType.Decimal,
            modifier = Modifier
        )
        Text("备注 (可选)", fontSize = 13.sp, color = label, modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp))
        DialogField(note, { note = it.take(20) }, "留下你的小心思~", KeyboardType.Text, Modifier)
    }
}

/** 弹窗里的输入框（拍一拍、转账、发红包共用）。 */
@Composable
internal fun DialogField(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    type: KeyboardType,
    modifier: Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(10.dp)
    ) {
        if (value.isEmpty()) {
            Text(text = hint, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = type),
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
