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
import com.baiyu.phone.domain.weibo.WeiboActionRunner
import com.baiyu.phone.ui.components.Avatar

/** 让角色行动：选一个角色，选做什么，可以补一句提示。 */
@Composable
internal fun WeiboActionDialog(
    onDismiss: () -> Unit,
    fixed: Pair<String, String>? = null,
    onDone: (charId: String, type: String, hint: String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by app.db.characterDao().all().collectAsStateWithLifecycle(emptyList())
    val chars = all.filter { !it.isGroup }
    var picked by remember { mutableStateOf(fixed?.first.orEmpty()) }
    var type by remember { mutableStateOf(WeiboActionRunner.POST) }
    var hint by remember { mutableStateOf("") }
    val types = listOf(
        WeiboActionRunner.POST to "发一条微博",
        WeiboActionRunner.COMMENT_PLAZA to "评论广场最新微博",
        WeiboActionRunner.COMMENT_USER to "评论我的最新微博",
    )
    val main = MaterialTheme.colorScheme.onSurface
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("取消", color = WeiboAccent, modifier = Modifier.clickable { onDismiss() }.padding(4.dp))
                    Text(
                        fixed?.second ?: "角色行动",
                        modifier = Modifier.weight(1f).wrapContentWidth(),
                        fontWeight = FontWeight.SemiBold,
                        color = main,
                    )
                    Text(
                        "完成",
                        color = if (picked.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else WeiboAccent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(enabled = picked.isNotBlank()) { onDone(picked, type, hint) }.padding(4.dp),
                    )
                }
                if (fixed == null) LazyColumn(Modifier.fillMaxWidth().heightIn(max = 200.dp)) {
                    items(chars, key = { it.id }) { c ->
                        Row(
                            Modifier.fillMaxWidth().clickable { picked = c.id }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(c.avatarPath, c.name, 36.dp)
                            Text(c.name, color = main, modifier = Modifier.weight(1f).padding(start = 10.dp))
                            if (picked == c.id) Text("✓", color = WeiboAccent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (fixed == null) HorizontalDivider()
                types.forEach { (key, label) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { type = key }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, color = main, modifier = Modifier.weight(1f))
                        if (type == key) Text("✓", color = WeiboAccent, fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedTextField(
                    value = hint,
                    onValueChange = { hint = it },
                    placeholder = { Text("给角色一点提示（可不填）") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4,
                )
            }
        }
    }
}
