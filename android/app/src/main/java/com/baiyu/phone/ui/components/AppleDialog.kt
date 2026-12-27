package com.baiyu.phone.ui.components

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

data class AppleAction(
    val text: String,
    val style: Style = Style.Normal,
    val onClick: () -> Unit
) {
    enum class Style { Normal, Bold, Destructive }
}

/** 苹果风格的居中弹窗外框：上面放内容，下面一排（或一列）按钮。 */
@Composable
internal fun AppleDialogFrame(
    onDismiss: () -> Unit,
    actions: List<AppleAction>,
    body: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val colors = MaterialTheme.colorScheme
        val dark = colors.background == Color.Black
        // 深色弹窗底是 #2c2c2e，里面的灰色小块要再亮一级才看得出来
        MaterialTheme(colorScheme = if (dark) colors.copy(surfaceVariant = Color(0xFF3A3A3C)) else colors) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (dark) Color(0xFF2C2C2E) else colors.surface,
                contentColor = colors.onSurface,
                modifier = Modifier.width(280.dp)
            ) {
                Column {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        content = body
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    if (actions.size == 2) {
                        Row(Modifier.height(IntrinsicSize.Min)) {
                            ActionCell(actions[0], Modifier.weight(1f))
                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ActionCell(actions[1], Modifier.weight(1f))
                        }
                    } else {
                        // 按钮多到一屏放不下时可以上下滑
                        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                            actions.forEachIndexed { index, action ->
                                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                ActionCell(action, Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionCell(action: AppleAction, modifier: Modifier) {
    val color = when (action.style) {
        AppleAction.Style.Destructive -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    Box(
        modifier = modifier.height(45.dp).clickable { action.onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = action.text,
            color = color,
            fontSize = 17.sp,
            fontWeight = if (action.style == AppleAction.Style.Bold) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

/** 标题 + 可选说明 + 若干按钮。两个按钮横排，更多按钮竖排。 */
@Composable
fun AppleDialog(
    title: String,
    actions: List<AppleAction>,
    onDismiss: () -> Unit,
    message: String? = null
) {
    AppleDialogFrame(onDismiss = onDismiss, actions = actions) {
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        if (message != null) {
            Text(
                text = message,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 16.dp)
                    .heightIn(max = (LocalConfiguration.current.screenHeightDp / 2).dp)
                    .verticalScroll(rememberScrollState())
            )
        }
    }
}
