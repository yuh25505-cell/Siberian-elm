package com.baiyu.phone.ui.space

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.space.FriendGroup
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.ScreenTopBar

/** 好友分组：一组一张卡片，点头像加入或移出。 */
@Composable
fun FriendGroupScreen(store: SpaceStore, characters: List<CharacterEntity>, onClose: () -> Unit) {
    val space by store.value.collectAsState()
    val friends = characters.filter { !it.isGroup }
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<FriendGroup?>(null) }
    var deleting by remember { mutableStateOf<FriendGroup?>(null) }
    var taken by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    fun toggle(group: FriendGroup, cid: String) = store.update { s ->
        val joining = cid !in (s.groups.firstOrNull { it.id == group.id }?.members ?: emptyList())
        s.copy(groups = s.groups.map {
            when {
                it.id == group.id -> it.copy(members = if (joining) it.members + cid else it.members - cid)
                joining -> it.copy(members = it.members - cid)
                else -> it
            }
        })
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = "分组",
            leading = { TextButton(onClick = onClose) { Text("完成", fontSize = 17.sp) } },
            trailing = { TextButton(onClick = { adding = true }) { Text("新建", fontSize = 17.sp) } }
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(space.groups, key = { it.id }) { g ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.surface).padding(vertical = 8.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            g.name,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).clickable { renaming = g }
                        )
                        TextButton(onClick = { deleting = g }) { Text("删除", color = colors.error) }
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(friends, key = { it.id }) { c ->
                            val inside = c.id in g.members
                            Column(
                                Modifier.width(60.dp).clickable { toggle(g, c.id) },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    Modifier.border(2.dp, if (inside) colors.primary else Color.Transparent, CircleShape)
                                        .padding(4.dp).alpha(if (inside) 1f else 0.4f)
                                ) {
                                    Avatar(c.avatarPath, c.name, 46.dp)
                                }
                                Text(
                                    c.name,
                                    fontSize = 12.sp,
                                    color = if (inside) colors.onSurface else colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun nameUsed(name: String, except: String) = space.groups.any { it.name == name && it.id != except }

    if (adding) {
        AppleInputDialog(
            title = "分组名",
            initial = "",
            confirmText = "保存",
            onConfirm = { v ->
                val name = v.trim()
                if (nameUsed(name, "")) {
                    taken = true
                } else if (name.isNotEmpty()) {
                    store.update { it.copy(groups = it.groups + FriendGroup(newId(), name)) }
                }
                adding = false
            },
            onDismiss = { adding = false }
        )
    }
    renaming?.let { g ->
        AppleInputDialog(
            title = "分组名",
            initial = g.name,
            confirmText = "保存",
            onConfirm = { v ->
                val name = v.trim()
                if (nameUsed(name, g.id)) {
                    taken = true
                } else if (name.isNotEmpty()) {
                    store.update { s -> s.copy(groups = s.groups.map { if (it.id == g.id) it.copy(name = name) else it }) }
                }
                renaming = null
            },
            onDismiss = { renaming = null }
        )
    }
    deleting?.let { g ->
        AppleDialog(
            title = "删除“${g.name}”？",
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
    if (taken) {
        AppleDialog(
            title = "这个分组名已经有了",
            onDismiss = { taken = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { taken = false })
        )
    }
}
