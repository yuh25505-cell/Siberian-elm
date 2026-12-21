package com.baiyu.phone.ui.weibo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.components.Avatar

/** 生成前选“围绕谁”：所有角色 / 不涉及角色 / 指定几个角色。完成时返回 null=所有，空列表=不涉及，其它=指定。 */
@Composable
internal fun WeiboTargetDialog(
    title: String,
    onDismiss: () -> Unit,
    onDone: (List<String>?) -> Unit,
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by app.db.characterDao().all().collectAsStateWithLifecycle(emptyList())
    val chars = all.filter { !it.isGroup }
    var mode by remember { mutableIntStateOf(0) }
    val picked = remember { mutableStateListOf<String>() }
    val main = MaterialTheme.colorScheme.onSurface
    val modes = listOf("所有角色", "不涉及角色", "指定角色")
    val ready = mode != 2 || picked.isNotEmpty()
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("取消", color = WeiboAccent, modifier = Modifier.clickable { onDismiss() }.padding(4.dp))
                    Text(
                        title,
                        modifier = Modifier.weight(1f).wrapContentWidth(),
                        fontWeight = FontWeight.SemiBold,
                        color = main,
                    )
                    Text(
                        "生成",
                        color = if (ready) WeiboAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(enabled = ready) {
                            onDone(when (mode) { 0 -> null; 1 -> emptyList(); else -> picked.toList() })
                        }.padding(4.dp),
                    )
                }
                modes.forEachIndexed { i, label ->
                    Row(Modifier.fillMaxWidth().clickable { mode = i }.padding(vertical = 4.dp)) {
                        Text(label, color = main, modifier = Modifier.weight(1f))
                        if (mode == i) Text("✓", color = WeiboAccent, fontWeight = FontWeight.Bold)
                    }
                }
                if (mode == 2) {
                    HorizontalDivider()
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
                        items(chars, key = { it.id }) { c ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    if (c.id in picked) picked.remove(c.id) else picked.add(c.id)
                                }.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Avatar(c.avatarPath, c.name, 36.dp)
                                Text(c.name, color = main, modifier = Modifier.weight(1f).padding(start = 10.dp))
                                if (c.id in picked) Text("✓", color = WeiboAccent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
