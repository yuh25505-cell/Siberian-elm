package com.baiyu.phone.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** 网页版弹窗的卡片：顶部标题和右侧按钮、中间内容、底部按钮。日间夜间跟软件当前外观走。 */
@Composable
fun WebModalCard(
    title: String,
    heightFraction: Float? = null,
    background: Color? = null,
    titleColor: Color = Color.Unspecified,
    action: (@Composable () -> Unit)? = null,
    footer: (@Composable RowScope.() -> Unit)? = null,
    body: @Composable ColumnScope.() -> Unit
) {
    val screen = LocalConfiguration.current.screenHeightDp
    val size = if (heightFraction != null) {
        Modifier.height((screen * heightFraction).dp)
    } else {
        Modifier.heightIn(max = (screen * 0.9f).dp)
    }
    val line = MaterialTheme.colorScheme.outlineVariant
    Surface(
        modifier = Modifier.fillMaxWidth(0.9f).then(size),
        shape = RoundedCornerShape(15.dp),
        color = background ?: if (isDarkLook()) Color(0xFF2C2C2E) else Color.White,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                    modifier = Modifier.weight(1f)
                )
                action?.invoke()
            }
            HorizontalDivider(color = line)
            Column(Modifier.fillMaxWidth().weight(1f, fill = heightFraction != null), content = body)
            if (footer != null) {
                HorizontalDivider(color = line)
                Row(
                    Modifier.fillMaxWidth().padding(15.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    content = footer
                )
            }
        }
    }
}

@Composable
fun WebModal(
    title: String,
    onDismiss: () -> Unit,
    heightFraction: Float? = null,
    background: Color? = null,
    titleColor: Color = Color.Unspecified,
    dismissOnOutside: Boolean = true,
    action: (@Composable () -> Unit)? = null,
    footer: (@Composable RowScope.() -> Unit)? = null,
    body: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = dismissOnOutside)
    ) {
        WebModalCard(title, heightFraction, background, titleColor, action, footer, body)
    }
}

@Composable
fun WebModalAction(text: String, onClick: () -> Unit) {
    Text(
        text,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 5.dp)
    )
}

@Composable
fun WebModalButton(text: String, filled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier
            .background(if (filled) accent else Color.Transparent, shape)
            .border(1.dp, accent, shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 16.sp, color = if (filled) Color.White else accent)
    }
}
