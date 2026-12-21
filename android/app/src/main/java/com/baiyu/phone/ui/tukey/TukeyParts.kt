package com.baiyu.phone.ui.tukey

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.baiyu.phone.data.tukey.TUKEY_DEFAULT_ICON
import com.baiyu.phone.ui.components.AppleAction
import java.io.File
import java.util.Locale

internal val TukeyAccent = Color(0xFF4DA6FF)
internal val TukeyExpense = Color(0xFFFF6482)
internal val TukeyIncome = Color(0xFF34C759)

internal fun money(d: Double): String = String.format(Locale.US, "%.2f", d)

/** 输入框里给人看的数字：整数不带小数点。 */
internal fun plain(d: Double): String = if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()

/** 图标图片：网址或本地文件，空的用默认图。 */
@Composable
internal fun TukeyImage(src: String, size: Dp, modifier: Modifier = Modifier, fallback: String = TUKEY_DEFAULT_ICON) {
    val model: Any = when {
        src.isBlank() -> fallback
        src.startsWith("http") -> src
        else -> File(src)
    }
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.size(size).clip(CircleShape)
    )
}

@Composable
internal fun TukeyField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(52.dp)
        )
        BasicTextField(
            value = value,
            onValueChange = onChange,
            enabled = enabled,
            singleLine = singleLine,
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            textStyle = TextStyle(
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 16.sp
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.weight(1f)
        )
    }
}

/** 居中的大弹窗（苹果样式）：标题、可滚动的内容、底下一排或一列按钮。 */
@Composable
internal fun TukeyDialog(
    title: String,
    onDismiss: () -> Unit,
    actions: List<AppleAction>,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).heightIn(max = 640.dp)
        ) {
            Column {
                if (title.isNotEmpty()) {
                    Text(
                        text = title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp)
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    content = content
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (actions.size == 2) {
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        ActionCell(actions[0], Modifier.weight(1f))
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ActionCell(actions[1], Modifier.weight(1f))
                    }
                } else {
                    actions.forEachIndexed { i, a ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ActionCell(a, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionCell(a: AppleAction, modifier: Modifier) {
    val color = if (a.style == AppleAction.Style.Destructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    Box(modifier.height(48.dp).clickable { a.onClick() }, contentAlignment = Alignment.Center) {
        Text(
            text = a.text,
            color = color,
            fontSize = 17.sp,
            fontWeight = if (a.style == AppleAction.Style.Bold) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
