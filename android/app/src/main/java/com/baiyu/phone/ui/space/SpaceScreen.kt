package com.baiyu.phone.ui.space

import com.baiyu.phone.ui.chat.rememberPageTemplate
import com.baiyu.phone.ui.chat.current
import com.baiyu.phone.ui.chat.DecorLayer
import com.baiyu.phone.domain.template.TemplatePage
import com.baiyu.phone.domain.template.CardKind
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.space.SpacePost
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.domain.NpcCodec
import com.baiyu.phone.domain.space.SpaceRunner
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.HeaderBack
import com.baiyu.phone.ui.components.HeaderIconButton
import com.baiyu.phone.ui.components.StrokeIcon
import com.baiyu.phone.ui.components.isNightLook
import com.baiyu.phone.ui.components.webHeaderBg
import java.io.File

/** 网址就直接用，本地图片按文件读。 */
fun imageModel(path: String): Any = if (path.startsWith("http")) path else File(path)

// 网页版默认背景和头像
private const val DEFAULT_COVER = "https://files.catbox.moe/r5heyt.gif"
private const val DEFAULT_AVATAR = "https://files.catbox.moe/q6z5fc.jpeg"

// 图标路径照抄网页版（24×24）
private val TRASH_ICON = listOf(
    "M3 6h18M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"
)
private val REFRESH_ICON = listOf("M23 4v6h-6", "M20.49 15a9 9 0 1 1-2.12-9.36L23 10")

@Composable
fun SpaceDialog(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = SpaceStore.get(app)
    val unread = store.value.collectAsStateWithLifecycle().value.unread
    LaunchedEffect(unread) { if (unread > 0) store.update { it.copy(unread = 0) } }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            SpaceScreen(onClose)
        }
    }
}

@Composable
private fun SpaceScreen(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = SpaceStore.get(app)
    val space by store.value.collectAsStateWithLifecycle()
    val characters by app.db.characterDao().all().collectAsStateWithLifecycle(initialValue = emptyList<CharacterEntity>())
    val busy by SpaceRunner.busy.collectAsStateWithLifecycle()
    val error by SpaceRunner.error.collectAsStateWithLifecycle()
    var albums by remember { mutableStateOf(false) }
    var grouping by remember { mutableStateOf(false) }
    var composing by remember { mutableStateOf<Compose?>(null) }
    var renaming by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var cleared by remember { mutableStateOf(false) }
    var summoning by remember { mutableStateOf<String?>(null) }
    var swiped by remember { mutableStateOf<String?>(null) }
    val me = space.nickname.ifBlank { "我" }
    val npcOwners = characters.filter { !it.isGroup && NpcCodec.decode(it.groupMeta).isNotEmpty() }
    val aiNames = characters.filter { !it.isGroup }.map { it.name }.toSet()
    val night = isNightLook()
    val accent = MaterialTheme.colorScheme.primary

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { app.avatars.saveFromUri(it) }?.let { p -> store.update { it.copy(cover = p) } }
    }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { app.avatars.saveFromUri(it) }?.let { p -> store.update { it.copy(avatar = p) } }
    }

    if (albums) {
        BackHandler { albums = false }
        AlbumListScreen { albums = false }
        return
    }

    if (grouping) {
        BackHandler { grouping = false }
        FriendGroupScreen(store, characters) { grouping = false }
        return
    }

    val template = rememberPageTemplate(TemplatePage.SPACE)
    val pageColor = template.page?.current()
        ?: if (night) MaterialTheme.colorScheme.background else Color(0xFFF0F2F5)

    Column(Modifier.fillMaxSize().background(pageColor)) {
        // 顶栏：返回、标题居中、右边刷新和清空
        Column(Modifier.fillMaxWidth().background(webHeaderBg()).statusBarsPadding()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Box(Modifier.align(Alignment.CenterStart)) { HeaderBack(onClose) }
                Text(
                    if (busy) "生成中…" else "好友动态",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.Center)
                )
                Row(Modifier.align(Alignment.CenterEnd)) {
                    HeaderIconButton({ if (!busy) SpaceRunner.newPosts(app) }) {
                        StrokeIcon(REFRESH_ICON, 20.dp, if (busy) accent.copy(alpha = 0.4f) else accent)
                    }
                    HeaderIconButton({ clearing = true }) { StrokeIcon(TRASH_ICON, 20.dp, accent) }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            DecorLayer(template.decors.filter { !it.above })
            LazyColumn(
                Modifier.fillMaxSize().navigationBarsPadding(),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                item {
                    Box(Modifier.fillMaxWidth().height(210.dp)) {
                        AsyncImage(
                            imageModel(space.cover.ifBlank { DEFAULT_COVER }),
                            null,
                            Modifier.fillMaxWidth().height(180.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { coverPicker.launch("image/*") },
                            contentScale = ContentScale.Crop
                        )
                        Row(
                            Modifier.align(Alignment.BottomStart).padding(start = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            AsyncImage(
                                imageModel(space.avatar.ifBlank { DEFAULT_AVATAR }),
                                null,
                                Modifier.size(70.dp)
                                    .shadow(3.dp, CircleShape)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(3.dp, Color.White, CircleShape)
                                    .clickable { avatarPicker.launch("image/*") },
                                contentScale = ContentScale.Crop
                            )
                            Text(
                                me,
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = LocalTextStyle.current.copy(
                                    shadow = Shadow(Color(0x80000000), Offset(0f, 2f), 6f)
                                ),
                                modifier = Modifier.clickable { renaming = true }.padding(bottom = 5.dp)
                            )
                        }
                    }
                }
                item {
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 15.dp, end = 15.dp, top = 10.dp, bottom = 15.dp)
                            .shadow(2.dp, shape)
                            .clip(shape)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ActionItem("说说", Modifier.weight(1f)) { composing = Compose(shuoshuo = true) }
                        ActionDivider()
                        ActionItem("动态", Modifier.weight(1f)) { composing = Compose(shuoshuo = false) }
                        ActionDivider()
                        ActionItem("相册", Modifier.weight(1f)) { albums = true }
                        ActionDivider()
                        ActionItem("分组", Modifier.weight(1f)) { grouping = true }
                    }
                }
                if (space.posts.isEmpty()) {
                    item {
                        Text(
                            "这里空空如也，快来发布第一条说说吧！",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 30.dp)
                        )
                    }
                }
                items(space.posts, key = { it.id }) { post: SpacePost ->
                    val c = characters.firstOrNull { it.id == post.author }
                    SpacePostCard(
                        post = post,
                        look = template.card(CardKind.SHARE),
                        name = if (post.author == "user") me else c?.name ?: "已删除角色",
                        avatar = if (post.author == "user") space.avatar.ifBlank { DEFAULT_AVATAR }
                        else c?.avatarPath.orEmpty(),
                        myAvatar = space.avatar.ifBlank { DEFAULT_AVATAR },
                        me = me,
                        aiNames = aiNames,
                        busy = busy,
                        opened = swiped == post.id,
                        onOpenedChange = { swiped = if (it) post.id else if (swiped == post.id) null else swiped },
                        onReact = { SpaceRunner.react(app, post.id) },
                        onEdit = { composing = Compose(shuoshuo = post.type == "shuoshuo", editing = post) },
                        onSummon = {
                            when {
                                post.author != "user" -> SpaceRunner.summon(app, post.id, post.author)
                                npcOwners.isEmpty() -> SpaceRunner.error.value = "当前没有任何角色拥有NPC库。"
                                else -> summoning = post.id
                            }
                        }
                    )
                }
            }
            DecorLayer(template.decors.filter { it.above })
        }
    }

    composing?.let { SpaceComposer(it) { composing = null } }

    summoning?.let { postId ->
        AppleDialog(
            title = "选择要召唤的NPC",
            onDismiss = { summoning = null },
            actions = listOf(
                AppleAction("召唤所有人") { summoning = null; SpaceRunner.summon(app, postId, null) }
            ) + npcOwners.map { owner ->
                AppleAction("只召唤 ${owner.name} 的朋友") { summoning = null; SpaceRunner.summon(app, postId, owner.id) }
            } + AppleAction("取消", AppleAction.Style.Bold) { summoning = null }
        )
    }

    if (renaming) {
        AppleInputDialog(
            title = "昵称",
            initial = me,
            confirmText = "保存",
            onConfirm = { v -> store.update { it.copy(nickname = v.trim()) }; renaming = false },
            onDismiss = { renaming = false }
        )
    }

    if (clearing) {
        AppleDialog(
            title = "确认清空",
            message = "此操作将永久删除所有好友动态（不包括微博和圈子），且无法恢复。确定要继续吗？",
            onDismiss = { clearing = false },
            actions = listOf(
                AppleAction("取消") { clearing = false },
                AppleAction("清空", AppleAction.Style.Destructive) {
                    store.update { it.copy(posts = emptyList()) }
                    clearing = false
                    cleared = true
                }
            )
        )
    }

    if (cleared) {
        AppleDialog(
            title = "所有好友动态已清空！",
            onDismiss = { cleared = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { cleared = false })
        )
    }

    error?.let {
        AppleDialog(
            title = it,
            onDismiss = { SpaceRunner.error.value = null },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { SpaceRunner.error.value = null })
        )
    }
}

@Composable
private fun ActionItem(text: String, modifier: Modifier, onClick: () -> Unit) {
    Text(
        text,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        modifier = modifier.clickable(onClick = onClick).padding(vertical = 8.dp)
    )
}

@Composable
private fun ActionDivider() {
    Box(Modifier.width(1.dp).height(20.dp).background(MaterialTheme.colorScheme.outlineVariant))
}
