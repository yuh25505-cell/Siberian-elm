package com.baiyu.phone.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.baiyu.phone.net.ModelList
import com.baiyu.phone.ui.components.GroupedRow
import kotlinx.coroutines.launch

/** “拉取模型列表”这一行，拉到后弹出居中列表，点一个就填进去。 */
@Composable
fun ModelPickerRow(url: String, keys: String, onPick: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    var loading by remember { mutableStateOf(false) }
    var models by remember { mutableStateOf<List<String>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    GroupedRow(if (loading) "正在拉取…" else "拉取模型列表", false) {
        if (loading) return@GroupedRow
        if (url.isBlank() || keys.isBlank()) {
            error = "请先填写地址和密钥"
            return@GroupedRow
        }
        loading = true
        scope.launch {
            runCatching { ModelList.fetch(url, keys) }
                .onSuccess { if (it.isEmpty()) error = "没有拉到模型" else models = it }
                .onFailure { error = "拉取失败：${it.message ?: "网络出错"}" }
            loading = false
        }
    }

    models?.let { list ->
        Dialog(onDismissRequest = { models = null }) {
            Surface(shape = RoundedCornerShape(14.dp), color = colors.surface) {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        "选择模型",
                        color = colors.onSurface,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 14.dp)
                    )
                    HorizontalDivider()
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(list) { name ->
                            Text(
                                name,
                                color = colors.onSurface,
                                fontSize = 16.sp,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    onPick(name)
                                    models = null
                                }.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                            HorizontalDivider()
                        }
                    }
                    Box(
                        Modifier.fillMaxWidth().clickable { models = null }.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) { Text("取消", color = colors.primary, fontSize = 17.sp) }
                }
            }
        }
    }

    error?.let {
        AlertDialog(
            onDismissRequest = { error = null },
            shape = RoundedCornerShape(14.dp),
            containerColor = colors.surface,
            title = { Text(it, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("好", fontSize = 17.sp) } }
        )
    }
}
