package com.baiyu.phone.ui.weibo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

internal val WeiboAccent = Color(0xFFFF8200)

/** 居中的编辑弹窗：fields 是“提示文字 to 初始内容”。 */
@Composable
internal fun WeiboFieldsDialog(
    title: String,
    fields: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    extra: @Composable () -> Unit = {},
    onDone: (List<String>) -> Unit,
) {
    val values = remember { mutableStateListOf<String>().apply { addAll(fields.map { it.second }) } }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("取消", color = WeiboAccent, modifier = Modifier.clickable { onDismiss() }.padding(4.dp))
                    Text(
                        title,
                        modifier = Modifier.weight(1f).wrapContentWidth(),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "完成",
                        color = WeiboAccent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onDone(values.toList()) }.padding(4.dp),
                    )
                }
                fields.forEachIndexed { i, f ->
                    OutlinedTextField(
                        value = values[i],
                        onValueChange = { values[i] = it },
                        placeholder = { Text(f.first) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 6,
                    )
                }
                extra()
            }
        }
    }
}

/** “1.2万”这种写法换成数字。 */
internal fun parseCount(s: String): Double {
    val unit = when {
        s.endsWith("亿") -> 1e8
        s.endsWith("万") -> 1e4
        else -> 1.0
    }
    return (s.trimEnd('亿', '万').trim().toDoubleOrNull() ?: 0.0) * unit
}
