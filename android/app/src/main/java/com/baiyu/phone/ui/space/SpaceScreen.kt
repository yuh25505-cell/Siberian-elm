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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.ScreenTopBar
import java.io.File

/** 网址就直接用，本地图片按文件读。 */
fun imageModel(path: String): Any = if (path.startsWith("http")) path else File(path)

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
    var summoning by remember { mutableStateOf<String?>(null) }
    val me = space.nickname.ifBlank { "我" }
    val npcOwners = characters.filter { !it.isGroup && NpcCodec.decode(it.groupMeta).isNotEmpty() }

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

    Column(Modifier.fillMaxSize().background(template.page?.current() ?: Color.Transparent)) {
        ScreenTopBar(
            title = if (busy) "生成中…" else "好友动态",
            leading = { TextButton(onClick = onClose) { Text("完成", fontSize = 17.sp) } },
            trailing = {
                Row {
                    TextButton(onClick = { SpaceRunner.newPosts(app) }, enabled = !busy) { Text("刷新", fontSize = 17.sp) }
                    TextButton(onClick = { clearing = true }) { Text("清空", fontSize = 17.sp) }
                }
            }
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
        DecorLayer(template.decors.filter { !it.above })
        LazyColumn(
            Modifier.fillMaxSize().navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Box(Modifier.fillMaxWidth().height(210.dp)) {
                    Box(
                        Modifier.fillMaxWidth().height(180.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { coverPicker.launch("image/*") }
                    ) {
                        if (space.cover.isNotBlank()) {
                            AsyncImage(imageModel(space.cover), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                    }
                    Row(
                        Modifier.align(Alignment.BottomEnd).padding(end = 16.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            me,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 12.dp, bottom = 34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                                .clickable { renaming = true }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                        Avatar(space.avatar, me, 76.dp, Modifier.clickable { avatarPicker.launch("image/*") })
                    }
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Shortcut("说说", Color(0xFFFF9500), Modifier.weight(1f)) { composing = Compose(shuoshuo = true) }
                    Shortcut("动态", Color(0xFF0A84FF), Modifier.weight(1f)) { composing = Compose(shuoshuo = false) }
                    Shortcut("相册", Color(0xFF34C759), Modifier.weight(1f)) { albums = true }
                    Shortcut("分组", Color(0xFFAF52DE), Modifier.weight(1f)) { grouping = true }
                }
            }
            items(space.posts, key = { it.id }) { post: SpacePost ->
                val c = characters.firstOrNull { it.id == post.author }
                SpacePostCard(
                    post = post,
                    look = template.card(CardKind.SHARE),
                    name = if (post.author == "user") me else c?.name ?: "已删除角色",
                    avatar = if (post.author == "user") space.avatar else c?.avatarPath.orEmpty(),
                    me = me,
                    busy = busy,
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
            title = "清空全部动态？",
            onDismiss = { clearing = false },
            actions = listOf(
                AppleAction("取消") { clearing = false },
                AppleAction("清空", AppleAction.Style.Destructive) {
                    store.update { it.copy(posts = emptyList()) }
                    clearing = false
                }
            )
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
private fun Shortcut(text: String, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text, color = tint, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}
