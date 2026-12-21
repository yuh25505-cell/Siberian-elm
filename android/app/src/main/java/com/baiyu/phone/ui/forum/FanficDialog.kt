package com.baiyu.phone.ui.forum

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.domain.forum.FanficRequest
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialogFrame

/** 居中弹窗：同人文创作要求。chars 是（名字，人设）。篇幅点一下在短篇和长篇连载之间切换。 */
@Composable
internal fun FanficDialog(chars: List<Pair<String, String>>, onDismiss: () -> Unit, onStart: (FanficRequest) -> Unit) {
    var a by remember { mutableStateOf(0) }
    var b by remember { mutableStateOf(1) }
    var long by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<Int?>(null) }
    var words by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("") }
    var world by remember { mutableStateOf("") }
    val main = MaterialTheme.colorScheme.onSurface

    @Composable
    fun row(label: String, name: String, onClick: () -> Unit) = Row(
        Modifier.fillMaxWidth().padding(top = 10.dp).clickable { onClick() },
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text("$name ›", color = Green, fontWeight = FontWeight.SemiBold)
    }

    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("取消", onClick = onDismiss),
            AppleAction("开始创作", AppleAction.Style.Bold) {
                if (a != b) {
                    onStart(
                        FanficRequest(
                            chars[a].first, chars[a].second, chars[b].first, chars[b].second,
                            words.trim(), type.trim(), style.trim(), world.trim(), long,
                        )
                    )
                }
            },
        ),
    ) {
        Text("同人创作", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
            row("角色A", chars[a].first) { picking = 0 }
            row("角色B", chars[b].first) { picking = 1 }
            row("篇幅", if (long) "长篇连载" else "短篇") { long = !long }
            Field("字数要求，例如 1500字", words) { words = it }
            Field("题材类型，例如 ABO、甜文", type) { type = it }
            Field("文风，例如 细腻、华丽", style) { style = it }
            Field("剧情和世界观", world, lines = 4) { world = it }
        }
    }

    picking?.let { slot ->
        AppleDialogFrame(onDismiss = { picking = null }, actions = listOf(AppleAction("取消") { picking = null })) {
            Text("选择角色", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Column(Modifier.padding(top = 6.dp).heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                chars.forEachIndexed { i, c ->
                    Text(
                        c.first,
                        color = if ((if (slot == 0) a else b) == i) Green else main,
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (slot == 0) a = i else b = i
                            picking = null
                        }.padding(vertical = 10.dp),
                    )
                }
            }
        }
    }
}
