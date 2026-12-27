package com.baiyu.phone.ui.stickers

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialogFrame

/** 移动表情到分类：选现有分类，或者直接打一个新分类名（打了字就以新分类为准）。 */
@Composable
internal fun MoveStickerDialog(
    tabs: List<Pair<String, String>>,
    current: String?,
    onConfirm: (target: String?, newName: String) -> Unit,
    onDismiss: () -> Unit
) {
    var picked by remember { mutableStateOf(current) }
    var name by remember { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme
    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("取消", onClick = onDismiss),
            AppleAction("确认移动", AppleAction.Style.Bold) { onConfirm(picked, name.trim()) }
        )
    ) {
        Text("移动表情到分类", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "选择一个现有分类",
            fontSize = 13.sp,
            color = colors.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        )
        Column(Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState())) {
            tabs.forEach { (id, label) ->
                Row(Modifier.fillMaxWidth().clickable { picked = id; name = "" }.padding(vertical = 9.dp)) {
                    Text(label, fontSize = 16.sp, maxLines = 1, modifier = Modifier.weight(1f))
                    if (picked == id && name.isBlank()) Text("✓", fontSize = 16.sp, color = colors.primary)
                }
            }
        }
        Text(
            "或",
            fontSize = 13.sp,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        )
        Text(
            "创建一个新分类",
            fontSize = 13.sp,
            color = colors.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        )
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(colors.surfaceVariant).padding(10.dp)
        ) {
            if (name.isEmpty()) Text("输入新分类的名称...", color = colors.onSurfaceVariant, fontSize = 16.sp)
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                textStyle = TextStyle(color = colors.onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
