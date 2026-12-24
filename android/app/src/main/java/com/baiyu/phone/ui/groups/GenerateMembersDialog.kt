package com.baiyu.phone.ui.groups

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialogFrame
import com.baiyu.phone.ui.components.FieldBlock
import com.baiyu.phone.ui.components.FieldRow

/** AI 生成成员的设置弹窗：人数 1～20，要求可不填。 */
@Composable
internal fun GenerateMembersDialog(onConfirm: (Int, String) -> Unit, onDismiss: () -> Unit) {
    var count by remember { mutableStateOf("3") }
    var wish by remember { mutableStateOf("") }
    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("取消", onClick = onDismiss),
            AppleAction("生成", AppleAction.Style.Bold) {
                val n = count.trim().toIntOrNull()
                if (n != null && n in 1..20) onConfirm(n, wish.trim())
            }
        )
    ) {
        Text("AI 生成成员", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        FieldRow("人数", count, KeyboardType.Number) { count = it }
        FieldBlock("要求", wish, minLines = 3) { wish = it }
    }
}
