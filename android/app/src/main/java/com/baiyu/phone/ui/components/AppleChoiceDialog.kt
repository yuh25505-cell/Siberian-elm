package com.baiyu.phone.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 苹果风格的选择弹窗：居中，一列选项，点选打勾，底下 取消/好。
 * options 里每项是 编号 对 显示的名字；multi 为 true 时可多选。
 */
@Composable
fun AppleChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    selected: Set<String>,
    multi: Boolean,
    emptyText: String,
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var picked by remember { mutableStateOf(selected) }
    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("取消", onClick = onDismiss),
            AppleAction("好", AppleAction.Style.Bold) { onConfirm(picked) }
        )
    ) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        if (options.isEmpty()) {
            Text(emptyText, fontSize = 15.sp, modifier = Modifier.padding(top = 12.dp))
        } else {
            Column(
                Modifier
                    .padding(top = 8.dp)
                    .heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                options.forEach { (id, label) ->
                    val on = id in picked
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                picked = when {
                                    !multi -> setOf(id)
                                    on -> picked - id
                                    else -> picked + id
                                }
                            }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            label,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (on) Text("✓", fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
