package com.baiyu.phone.ui.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.ScreenTopBar

/**
 * 建群页：没有返回键，左上“取消”，右上“下一步”；上面一排是已选成员的小头像（点一下取消选中），
 * 下面是角色列表，每行左边一个圆圈，点一下选中。选够 2 个再点“下一步”，输入群名后建群并进入群聊。
 */
@Composable
fun GroupCreateScreen(onClose: () -> Unit, onCreated: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: GroupCreateViewModel = viewModel { GroupCreateViewModel(app) }
    val list by vm.candidates.collectAsStateWithLifecycle()

    var naming by remember { mutableStateOf(false) }
    var tooFew by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        ScreenTopBar(
            title = if (vm.picked.isEmpty()) "选择成员" else "选择成员（${vm.picked.size}）",
            leading = { TextButton(onClick = onClose) { Text("取消", fontSize = 17.sp) } },
            trailing = {
                TextButton(onClick = { if (vm.picked.size < 2) tooFew = true else naming = true }) {
                    Text("下一步", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        )
        if (vm.picked.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(vm.picked, key = { it }) { id ->
                    val c = list.firstOrNull { it.id == id }
                    if (c != null) {
                        Column(
                            Modifier.width(56.dp).clickable { vm.toggle(id) },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Avatar(c.avatarPath, c.name, 48.dp)
                            Text(
                                c.name,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (list.isEmpty()) {
                item {
                    Text(
                        "还没有角色，先回到首页创建角色",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp)
                    )
                }
            }
            items(list, key = { it.id }) { c ->
                val on = c.id in vm.picked
                Column(Modifier.fillMaxWidth().clickable { vm.toggle(c.id) }) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    if (on) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (on) Text("✓", fontSize = 14.sp, color = Color.White)
                        }
                        Avatar(c.avatarPath, c.name, 40.dp, Modifier.padding(start = 14.dp))
                        Text(
                            c.name,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = 12.dp)
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 94.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
        Column(Modifier.navigationBarsPadding()) {}
    }

    if (naming) {
        AppleInputDialog(
            title = "设置群名",
            initial = "我们的群聊",
            confirmText = "创建",
            onConfirm = { name ->
                naming = false
                vm.create(name, onCreated)
            },
            onDismiss = { naming = false }
        )
    }

    if (tooFew) {
        AppleDialog(
            title = "再选几位",
            message = "创建群聊至少需要选择2个联系人。",
            onDismiss = { tooFew = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { tooFew = false })
        )
    }
}
