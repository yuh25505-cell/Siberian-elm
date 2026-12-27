package com.baiyu.phone.ui.characters

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.space.FriendGroup
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

/** 网页版的“管理好友分组”弹窗。 */
@Composable
internal fun GroupManagerDialog(store: SpaceStore, onDismiss: () -> Unit) {
    val space by store.value.collectAsState()
    var name by remember { mutableStateOf("") }
    var warning by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<FriendGroup?>(null) }
    val colors = MaterialTheme.colorScheme

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(14.dp), color = colors.surface) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "管理好友分组", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 18.dp, bottom = 12.dp)
                )
                Row(
                    Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(colors.background)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        if (name.isEmpty()) Text("输入分组名...", fontSize = 16.sp, color = colors.onSurfaceVariant)
                        BasicTextField(
                            value = name,
                            onValueChange = { name = it },
                            singleLine = true,
                            textStyle = TextStyle(color = colors.onSurface, fontSize = 16.sp),
                            cursorBrush = SolidColor(colors.primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        "添加", color = colors.primary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            val value = name.trim()
                            when {
                                value.isEmpty() -> warning = "分组名不能为空！"
                                space.groups.any { it.name == value } -> warning = "分组 \"$value\" 已经存在了，换个名字吧！"
                                else -> {
                                    store.update { it.copy(groups = it.groups + FriendGroup(newId(), value)) }
                                    name = ""
                                }
                            }
                        }.padding(6.dp)
                    )
                }
                Column(
                    Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (space.groups.isEmpty()) {
                        Text("还没有任何分组", color = colors.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                    space.groups.forEach { g ->
                        Row(
                            Modifier.fillMaxWidth().border(1.dp, colors.outlineVariant, RoundedCornerShape(8.dp))
                                .padding(start = 12.dp, end = 7.dp, top = 7.dp, bottom = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(g.name, fontWeight = FontWeight.Medium, color = colors.onSurface, modifier = Modifier.weight(1f))
                            Text("×", fontSize = 20.sp, color = colors.error, modifier = Modifier.clickable { deleting = g }.padding(5.dp))
                        }
                    }
                }
                HorizontalDivider()
                Text(
                    "完成", color = colors.primary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onDismiss).padding(vertical = 12.dp)
                )
            }
        }
    }

    warning?.let {
        AppleDialog(
            title = "提示",
            message = it,
            onDismiss = { warning = null },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { warning = null })
        )
    }
    deleting?.let { g ->
        AppleDialog(
            title = "确认删除",
            message = "删除分组后，该组内的好友将变为“未分组”。确定要删除吗？",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.update { s -> s.copy(groups = s.groups.filter { it.id != g.id }) }
                    deleting = null
                }
            )
        )
    }
}
