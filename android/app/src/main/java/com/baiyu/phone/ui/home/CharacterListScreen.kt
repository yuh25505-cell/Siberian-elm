package com.baiyu.phone.ui.home

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.Remark
import com.baiyu.phone.common.formatListTime
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.data.settings.Relation
import com.baiyu.phone.data.settings.RelationStore
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.domain.StatusText
import com.baiyu.phone.ui.characters.SparkBadges
import com.baiyu.phone.ui.chat.PatDialog
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.HeaderBack
import com.baiyu.phone.ui.components.HeaderIconButton
import com.baiyu.phone.ui.components.StrokeIcon
import com.baiyu.phone.ui.components.isNightLook
import com.baiyu.phone.ui.components.webHeaderBg
import com.baiyu.phone.ui.components.webNavBg
import com.baiyu.phone.ui.favorite.FavoritesScreen
import com.baiyu.phone.ui.memory.MemoriesScreen
import com.baiyu.phone.ui.space.SpaceDialog
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// 图标路径照抄网页版（24×24）
private val GROUP_ICON = listOf(
    "M17.5 17.5C19.1569 17.5 20.5 16.1569 20.5 14.5C20.5 12.8431 19.1569 11.5 17.5 11.5C15.8431 11.5 14.5 12.8431 14.5 14.5C14.5 16.1569 15.8431 17.5 17.5 17.5Z",
    "M21 21L19 19",
    "M8.5 11.5C10.1569 11.5 11.5 10.1569 11.5 8.5C11.5 6.84315 10.1569 5.5 8.5 5.5C6.84315 5.5 5.5 6.84315 5.5 8.5C5.5 10.1569 6.84315 11.5 8.5 11.5Z",
    "M12.5 14.5H4.5C3.39543 14.5 2.5 15.3954 2.5 16.5V18.5H12.5"
)
private val IMPORT_ICON = listOf(
    "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4",
    "M17 8L12 3L7 8",
    "M12 3V15"
)

@Composable
private fun SwipeActionButton(text: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.width(80.dp).fillMaxHeight().background(color).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

/** 左滑露出“置顶/取消置顶”和“删除”两个 80 宽的按钮，和网页版一样。 */
@Composable
private fun SwipeRow(
    opened: Boolean,
    pinned: Boolean,
    background: Color,
    onOpenedChange: (Boolean) -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit,
    content: @Composable () -> Unit
) {
    val actionPx = with(LocalDensity.current) { 160.dp.toPx() }
    var dragging by remember { mutableStateOf(false) }
    var dragX by remember { mutableFloatStateOf(0f) }
    val settled by animateFloatAsState(if (opened) -actionPx else 0f, tween(300), label = "swipe")
    val shown = if (dragging) dragX else settled
    Box(Modifier.fillMaxWidth().clipToBounds()) {
        Row(Modifier.matchParentSize(), horizontalArrangement = Arrangement.End) {
            SwipeActionButton(
                if (pinned) "取消置顶" else "置顶",
                if (pinned) Color(0xFF777777) else Color(0xFFF0AD4E),
                onPin
            )
            SwipeActionButton("删除", Color(0xFFFF3B30), onDelete)
        }
        Box(
            Modifier
                .offset { IntOffset(shown.roundToInt(), 0) }
                .background(background)
                .draggable(
                    state = rememberDraggableState { d -> dragX = (dragX + d).coerceIn(-actionPx, 0f) },
                    orientation = Orientation.Horizontal,
                    onDragStarted = { dragX = settled; dragging = true },
                    onDragStopped = {
                        dragging = false
                        onOpenedChange(dragX < -actionPx / 2)
                    }
                )
        ) { content() }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CharacterListScreen(
    onOpenChat: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenSettings: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onCreateCharacter: () -> Unit,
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
    val scope = rememberCoroutineScope()
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val night = isNightLook()
    val accent = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val divider = MaterialTheme.colorScheme.outlineVariant

    var folded by remember { mutableStateOf(setOf<String>()) }
    var openedId by remember { mutableStateOf<String?>(null) }
    var menuFor by remember { mutableStateOf<CharacterEntity?>(null) }
    var deleting by remember { mutableStateOf<CharacterEntity?>(null) }
    var patFor by remember { mutableStateOf<CharacterEntity?>(null) }
    var importFailed by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var showSpace by remember { mutableStateOf(false) }
    var showFavorites by remember { mutableStateOf(false) }
    var showMemories by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.import(uri) { id ->
                if (id != null) onOpenChat(id) else importFailed = true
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
        val relation = relations.of(c.id)
        val latest by remember(c.id, c.isGroup) {
            if (c.isGroup) flowOf<String?>(null) else app.db.messageDao().latestStatus(c.id)
        }.collectAsStateWithLifecycle(initialValue = null)
        val rowBg = if (c.isPinned) (if (night) Color(0xFF3A3A3C) else Color(0xFFF0F2F5))
        else MaterialTheme.colorScheme.surface
        SwipeRow(
            opened = openedId == c.id,
            pinned = c.isPinned,
            background = rowBg,
            onOpenedChange = { openedId = if (it) c.id else if (openedId == c.id) null else openedId },
            onPin = { openedId = null; vm.togglePin(c) },
            onDelete = { openedId = null; deleting = c }
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { if (openedId == c.id) openedId = null else onOpenChat(c.id) },
                        onLongClick = { menuFor = c }
                    )
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.clip(CircleShape).clickable { patFor = c }) {
                        Avatar(c.avatarPath, c.name, 45.dp)
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                Remark.of(looks.picks, c),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (c.isGroup) {
                                Text(
                                    "群聊",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(accent.copy(alpha = 0.12f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            } else {
                                SparkBadges(c.id)
                            }
                        }
                        val pending = !c.isGroup && relation.status == Relation.PENDING_USER
                        val blocked = !c.isGroup && relation.status == Relation.BLOCKED_BY_AI
                        Text(
                            when {
                                pending -> "[好友申请] ${relation.reason.ifBlank { "请求添加你为好友" }}"
                                blocked -> "[你已被对方拉黑]"
                                c.isGroup -> c.lastPreview
                                else -> "[${StatusText.of(looks.picks[StatusText.key(c.id)], latest)}]"
                            },
                            fontSize = 13.sp,
                            fontStyle = FontStyle.Italic,
                            color = when {
                                pending -> Color(0xFFFF8C00)
                                blocked -> Color(0xFFDC3545)
                                c.isGroup -> secondary
                                else -> Color(0xFFB5B5B5)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    Column(
                        Modifier.padding(start = 8.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            formatListTime(c.updatedAt),
                            fontSize = 12.sp,
                            color = secondary,
                            textAlign = TextAlign.End,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Box(
                            Modifier.width(40.dp).padding(top = if (c.unreadCount > 0) 20.dp else 0.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            if (c.unreadCount > 0) {
                                Text(
                                    text = if (c.unreadCount > 99) "99+" else c.unreadCount.toString(),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 20.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFFFF3B30))
                                        .padding(horizontal = 6.dp)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = divider)
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // 顶栏：左边返回，中间“消息”，右边创建群聊、导入角色卡、+
        Column(Modifier.fillMaxWidth().background(webHeaderBg()).statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeaderBack { back?.onBackPressed() }
                Text("消息", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    HeaderIconButton(onCreateGroup) { StrokeIcon(GROUP_ICON, 24.dp, accent) }
                    HeaderIconButton({ picker.launch(arrayOf("*/*")) }) { StrokeIcon(IMPORT_ICON, 22.dp, accent) }
                    HeaderIconButton({ creating = true }) {
                        Text("+", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = accent)
                    }
                }
            }
            HorizontalDivider(color = divider)
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            items(pinned, key = { it.id }) { row(it) }
            sections.forEach { (group, members) ->
                val closed = group.id in folded
                item(key = "group:${group.id}") {
                    val turn by animateFloatAsState(if (closed) -90f else 0f, label = "arrow")
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { folded = if (closed) folded - group.id else folded + group.id }
                            .padding(horizontal = 15.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("▼", fontSize = 14.sp, modifier = Modifier.rotate(turn))
                        Spacer(Modifier.width(8.dp))
                        Text(group.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (!closed) items(members, key = { it.id }) { row(it) }
            }
            items(rest, key = { it.id }) { row(it) }
        }
        // 底部四项：消息 / 动态 / 回忆 / 收藏
        Column(Modifier.fillMaxWidth().background(webNavBg()).navigationBarsPadding()) {
            HorizontalDivider(color = divider)
            Row(Modifier.fillMaxWidth()) {
                Text(
                    "消息",
                    color = accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(vertical = 13.dp)
                )
                Row(
                    modifier = Modifier.weight(1f).clickable { showSpace = true }.padding(vertical = 13.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("动态", color = secondary, fontSize = 14.sp)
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
                    color = secondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clickable { showMemories = true }.padding(vertical = 13.dp)
                )
                Text(
                    "收藏",
                    color = secondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clickable { showFavorites = true }.padding(vertical = 13.dp)
                )
            }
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

    patFor?.let { c ->
        PatDialog(
            name = c.name,
            onConfirm = { suffix ->
                patFor = null
                scope.launch { app.repository.addUserPat(c.id, c.name, suffix) }
            },
            onDismiss = { patFor = null }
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

    if (creating) {
        AppleInputDialog(
            title = "创建新聊天",
            message = "请输入Ta的名字",
            initial = "",
            confirmText = "确定",
            onConfirm = { text -> creating = false; if (text.isNotBlank()) vm.createChat(text.trim()) },
            onDismiss = { creating = false }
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
