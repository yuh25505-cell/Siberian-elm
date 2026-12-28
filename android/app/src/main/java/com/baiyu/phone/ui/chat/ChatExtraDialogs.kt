package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialogFrame

/** 拍一拍：可以不填后缀，直接拍。弹出来的时候屏幕抖一下。 */
@Composable
fun PatDialog(name: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var suffix by remember { mutableStateOf("") }
    val view = LocalView.current
    LaunchedEffect(Unit) { shakeScreen(view) }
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

/** 处理对方转账的弹窗：和网页版一样的粉色卡片，右上角叉掉，下面两个按钮。 */
@Composable
internal fun TransferActionDialog(
    from: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onDismiss: () -> Unit
) {
    val dark = webDark()
    val card = if (dark) Color(0xFF2C2C2E) else Color(0xFFFFF0F5)
    val edge = if (dark) Color(0xFF5A3A48) else Color(0xFFFFCCE0)
    val title = if (dark) Color(0xFFE79AB8) else Color(0xFFA35C7B)
    val body = if (dark) Color(0xFFD1D1D6) else Color(0xFF555555)
    val shape = RoundedCornerShape(20.dp)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.width(290.dp).clip(shape).background(card).border(1.dp, edge, shape)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("请选择操作", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = title)
                Text(
                    buildAnnotatedString {
                        append("你收到了来自 ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(from) }
                        append(" 的一笔转账。")
                    },
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = body,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 15.dp, bottom = 25.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                    TransferAction("残忍拒绝", listOf(Color(0xFFC2C2C2), Color(0xFFA0A0A0)), Modifier.weight(1f), onDecline)
                    TransferAction("开心收下", listOf(Color(0xFFFF85B3), Color(0xFFFF69B4)), Modifier.weight(1f), onAccept)
                }
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.1f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text("×", fontSize = 20.sp, color = title)
            }
        }
    }
}

@Composable
private fun TransferAction(text: String, colors: List<Color>, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(colors))
            .clickable(onClick = onClick)
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}
