package com.baiyu.phone.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.Remark
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.data.settings.Relation
import com.baiyu.phone.data.settings.RelationStore
import com.baiyu.phone.common.formatListTime
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.ui.characters.SparkBadges
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.ScreenTopBar
import com.baiyu.phone.ui.favorite.FavoritesScreen
import com.baiyu.phone.ui.memory.MemoriesScreen
import com.baiyu.phone.ui.space.SpaceDialog

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CharacterListScreen(
    onOpenChat: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onCreateCharacter: () -> Unit,
    onCreateGroup: () -> Unit,
    onEditCharacter: (String) -> Unit,
    onEditGroup: (String) -> Unit
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: CharacterListViewModel = viewModel { CharacterListViewModel(app.characters, app.cardImporter) }
    val list by vm.characters.collectAsStateWithLifecycle()
    val space = SpaceStore.get(app).value.collectAsStateWithLifecycle().value
    val spaceUnread = space.unread
    val looks by LookStore.get(app).value.collectAsStateWithLifecycle()

    val relations by RelationStore.get(app).value.collectAsStateWithLifecycle()

    var folded by remember { mutableStateOf(setOf<String>()) }
    var creating by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<CharacterEntity?>(null) }
    var deleting by remember { mutableStateOf<CharacterEntity?>(null) }
    var importFailed by remember { mutableStateOf(false) }
    var showSpace by remember { mutableStateOf(false) }
    var showFavorites by remember { mutableStateOf(false) }
    var showMemories by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.import(uri) { id ->
                if (id != null) {
                    onOpenChat(id)
                } else {
                    importFailed = true
                }
            }
        }
    }

    // 顺序同网页版：置顶 → 各好友分组（按组里最新消息排）→ 群聊和没分组的
    val pinned = list.filter { it.isPinned }.sortedByDescending { it.updatedAt }
    val others = list.filter { !it.isPinned }.sortedByDescending { it.updatedAt }
    val sections = space.groups
        .map { g -> g to others.filter { c -> !c.isGroup && space.groups.firstOrNull { c.id in it.members }?.id == g.id } }
        .filter { it.second.isNotEmpty() }
        .sortedByDescending { it.second.first().updatedAt }
    val grouped = sections.flatMap { s -> s.second.map { it.id } }.toSet()
    val rest = others.filter { it.id !in grouped }

    val row: @Composable (CharacterEntity) -> Unit = { c ->
        Column(
            Modifier
                .fillMaxWidth()
                .background(
                    if (c.isPinned) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    else Color.Transparent
                )
                .combinedClickable(
                    onClick = { onOpenChat(c.id) },
                    onLongClick = { menuFor = c }
                )
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Avatar(c.avatarPath, c.name, 50.dp)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                Remark.of(looks.picks, c),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (!c.isGroup) SparkBadges(c.id)
                        }
                        Text(
                            formatListTime(c.updatedAt),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val relation = relations.of(c.id)
                        Text(
                            when (relation.status) {
                                Relation.PENDING_USER -> "[好友申请] ${relation.reason}"
                                Relation.BLOCKED_BY_AI -> "[你已被对方拉黑]"
                                else -> c.lastPreview
                            },
                            fontSize = 15.sp,
                            color = when (relation.status) {
                                Relation.PENDING_USER -> Color(0xFFFF9500)
                                Relation.BLOCKED_BY_AI -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (c.unreadCount > 0) {
                            Text(
                                text = if (c.unreadCount > 99) "99+" else c.unreadCount.toString(),
                                fontSize = 12.sp,
                                color = Color.White,
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.error)
                                    .padding(horizontal = 7.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(start = 78.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        ScreenTopBar(
            title = "",
            leading = { TextButton(onClick = onOpenSettings) { Text("设置", fontSize = 17.sp) } },
            trailing = { TextButton(onClick = { creating = true }) { Text("新建", fontSize = 17.sp) } }
        )
        Text(
            text = "白榆",
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
        )
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(pinned, key = { it.id }) { row(it) }
            sections.forEach { (group, members) ->
                val closed = group.id in folded
                item(key = "group:${group.id}") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { folded = if (closed) folded - group.id else folded + group.id }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (closed) "▸" else "▾",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            group.name,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }
                if (!closed) items(members, key = { it.id }) { row(it) }
            }
            items(rest, key = { it.id }) { row(it) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Text(
                "消息",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).padding(vertical = 14.dp)
            )
            Row(
                modifier = Modifier.weight(1f).clickable { showSpace = true }.padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "动态",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp
                )
                if (spaceUnread > 0) {
                    Text(
                        text = if (spaceUnread > 99) "99+" else spaceUnread.toString(),
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error)
                            .padding(horizontal = 6.dp)
                    )
                }
            }
            Text(
                "回忆",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clickable { showMemories = true }.padding(vertical = 14.dp)
            )
            Text(
                "收藏",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clickable { showFavorites = true }.padding(vertical = 14.dp)
            )
        }
    }

    if (showSpace) {
        SpaceDialog { showSpace = false }
    }

    if (showFavorites) {
        Dialog(
            onDismissRequest = { showFavorites = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            FavoritesScreen()
        }
    }

    if (showMemories) {
        Dialog(
            onDismissRequest = { showMemories = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            MemoriesScreen()
        }
    }

    if (creating) {
        AppleDialog(
            title = "新建",
            onDismiss = { creating = false },
            actions = listOf(
                AppleAction("手动创建角色") { creating = false; onCreateCharacter() },
                AppleAction("导入角色卡") { creating = false; picker.launch(arrayOf("*/*")) },
                AppleAction("创建群聊") { creating = false; onCreateGroup() },
                AppleAction("取消", AppleAction.Style.Bold) { creating = false }
            )
        )
    }

    menuFor?.let { c ->
        AppleDialog(
            title = Remark.of(looks.picks, c),
            onDismiss = { menuFor = null },
            actions = listOf(
                AppleAction(if (c.isPinned) "取消置顶" else "置顶") { menuFor = null; vm.togglePin(c) },
                AppleAction(if (c.isGroup) "群设定" else "角色设定") {
                    menuFor = null
                    if (c.isGroup) onEditGroup(c.id) else onEditCharacter(c.id)
                },
                AppleAction("删除", AppleAction.Style.Destructive) { menuFor = null; deleting = c },
                AppleAction("取消", AppleAction.Style.Bold) { menuFor = null }
            )
        )
    }

    deleting?.let { c ->
        AppleDialog(
            title = if (c.isGroup) "删除这个群聊？" else "删除这个角色？",
            message = "聊天记录会一起删除",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    deleting = null
                    vm.delete(c.id)
                }
            )
        )
    }

    if (importFailed) {
        AppleDialog(
            title = "导入失败",
            message = "这个文件不是能识别的角色卡",
            onDismiss = { importFailed = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { importFailed = false })
        )
    }
}
