package com.baiyu.phone.ui.favorite

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.favorite.Favorite
import com.baiyu.phone.data.favorite.FavoriteStore
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.data.space.ME
import com.baiyu.phone.data.space.PostType
import com.baiyu.phone.data.space.Space
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.WebPageHeader
import com.baiyu.phone.ui.components.isNightLook
import com.baiyu.phone.ui.components.webNavBg
import com.baiyu.phone.ui.space.imageModel

private const val TEXT_IMAGE_COVER = "https://i.postimg.cc/KYr2qRCK/1.jpg"
private val Red = Color(0xFFFF3B30)

/** 动态收藏还没有副本时，从原动态里抄一份。找不到返回 null。 */
private fun snapshot(f: Favorite, space: Space, chats: List<CharacterEntity>): Favorite? {
    if (f.source != "来自动态" || f.postId.isNotBlank()) return null
    val found = space.posts.firstOrNull { p ->
        val kept = listOf(p.text, if (p.type == PostType.TEXT_IMAGE) p.desc else "")
            .filter { it.isNotBlank() }.joinToString("\n").ifBlank { "[图片]" }
        val authorName = chats.firstOrNull { it.id == p.author }?.name
        kept == f.text && (authorName == f.author || p.author == ME && chats.none { it.name == f.author })
    } ?: return null
    return f.copy(
        postId = found.id,
        body = found.text,
        images = if (found.type == PostType.IMAGE) (listOf(found.image) + found.more).filter { it.isNotBlank() } else emptyList(),
        hidden = if (found.type == PostType.TEXT_IMAGE) found.desc else "",
        likes = found.likes.map { if (it == ME) "我" else it },
        comments = found.comments.map { it.name + "：" + it.text }
    )
}

@Composable
fun FavoritesScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as BaiyuApp
    val store = remember { FavoriteStore.get(context) }
    val all by store.items.collectAsState()
    val space by remember { SpaceStore.get(app) }.value.collectAsState()
    val looks by LookStore.get(app).value.collectAsState()
    val chats by remember { app.characters.all() }.collectAsState(emptyList<CharacterEntity>())
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirm by remember { mutableStateOf(false) }
    var removed by remember { mutableStateOf(false) }
    var hidden by remember { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    val night = isNightLook()
    val shown = all.filter { it.text.contains(query, true) || it.author.contains(query, true) }

    LaunchedEffect(all, chats, space) {
        if (chats.isNotEmpty()) store.fill(all.mapNotNull { snapshot(it, space, chats) })
    }

    Column(Modifier.fillMaxSize().background(if (night) colors.background else Color(0xFFF9F9F9))) {
        WebPageHeader("我的收藏", { back?.onBackPressed() }) {
            Text(
                if (editing) "完成" else "编辑",
                color = colors.primary,
                fontSize = 16.sp,
                modifier = Modifier.clickable { editing = !editing; selected = emptySet() }.padding(5.dp)
            )
        }
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface, fontSize = 14.sp),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 10.dp),
            decorationBox = { field ->
                Row(
                    Modifier.clip(RoundedCornerShape(18.dp)).background(colors.surface)
                        .border(1.dp, colors.outlineVariant, RoundedCornerShape(18.dp))
                        .padding(horizontal = 15.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text("搜索收藏的标题、内容或作者...", fontSize = 14.sp, color = colors.onSurfaceVariant)
                        field()
                    }
                    if (query.isNotEmpty()) {
                        Text("×", fontSize = 18.sp, color = colors.onSurfaceVariant, modifier = Modifier.clickable { query = "" })
                    }
                }
            }
        )
        if (shown.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Text(
                    if (query.isEmpty()) "你的收藏夹是空的，\n快去动态或聊天中收藏喜欢的内容吧！" else "未找到相关收藏",
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 50.dp)
                )
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(15.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp)
            ) {
                items(shown, key = { it.id }) { item ->
                    val chat = chats.firstOrNull { it.id == item.chatId }
                    val person = chats.firstOrNull { !it.isGroup && it.name == item.author }
                    val avatar = when {
                        chat != null && item.author == "我" -> looks.picks[LookStore.myAvatar(chat.id)].orEmpty()
                        chat != null && !chat.isGroup -> chat.avatarPath
                        person != null -> person.avatarPath
                        item.chatId.isBlank() -> space.avatar
                        else -> ""
                    }
                    val toggle = {
                        selected = if (item.id in selected) selected - item.id else selected + item.id
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = editing, onClick = toggle),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (editing) {
                            val on = item.id in selected
                            Box(
                                Modifier.padding(end = 15.dp).size(20.dp).clip(CircleShape)
                                    .background(if (on) colors.primary else colors.surface)
                                    .border(2.dp, if (on) colors.primary else Color(0xFFCCCCCC), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (on) Text("✓", color = Color.White, fontSize = 12.sp, lineHeight = 14.sp)
                            }
                        }
                        Column(
                            Modifier.weight(1f).shadow(1.dp, RoundedCornerShape(12.dp))
                                .background(colors.surface, RoundedCornerShape(12.dp)).padding(15.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (avatar.startsWith("http")) {
                                    AsyncImage(avatar, null, Modifier.size(36.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                                } else {
                                    Avatar(avatar, item.author, 36.dp)
                                }
                                Text(
                                    item.author,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    if (chat != null) "来自与 ${chat.name} 的聊天" else item.source,
                                    fontSize = 12.sp,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            // 聊天里收藏的图片、表情：只显示图，完整显示不裁切
                            val picture = item.postId.isBlank() && item.images.isNotEmpty()
                            val content = when {
                                picture -> ""
                                item.postId.isBlank() -> item.text
                                else -> item.body
                            }
                            if (content.isNotBlank()) {
                                Text(
                                    content,
                                    fontSize = 14.sp,
                                    lineHeight = 22.sp,
                                    color = colors.onSurface,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                            item.images.forEach {
                                if (picture) {
                                    AsyncImage(
                                        imageModel(it), null,
                                        Modifier.padding(top = 12.dp).size(160.dp).clip(RoundedCornerShape(10.dp)),
                                        alignment = Alignment.TopStart,
                                        contentScale = ContentScale.Fit
                                    )
                                } else {
                                    AsyncImage(
                                        imageModel(it), null,
                                        Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(max = 260.dp).clip(RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            }
                            if (item.hidden.isNotBlank()) {
                                AsyncImage(
                                    TEXT_IMAGE_COVER, null,
                                    Modifier.padding(top = 8.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                                        .clickable { if (editing) toggle() else hidden = item.hidden },
                                    contentScale = ContentScale.Crop
                                )
                            }
                            if (item.likes.isNotEmpty()) {
                                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.outlineVariant)
                                Text("♥ " + item.likes.joinToString("、") + " 觉得很赞", fontSize = 13.sp, color = colors.primary)
                            }
                            if (item.comments.isNotEmpty()) {
                                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.outlineVariant)
                                item.comments.forEach { Text(it, fontSize = 13.sp, color = colors.onSurface) }
                            }
                        }
                    }
                }
            }
        }
        if (editing) {
            Column(Modifier.fillMaxWidth().background(webNavBg()).navigationBarsPadding()) {
                HorizontalDivider(color = colors.outlineVariant)
                Text(
                    "删除 (${selected.size})",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(8.dp)).background(Red)
                        .clickable { if (selected.isNotEmpty()) confirm = true }
                        .padding(12.dp)
                )
            }
        }
    }

    if (confirm) {
        AppleDialog(
            title = "确认删除",
            message = "确定要从收藏夹中移除这 ${selected.size} 条内容吗？",
            onDismiss = { confirm = false },
            actions = listOf(
                AppleAction("取消") { confirm = false },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.remove(selected)
                    selected = emptySet()
                    editing = false
                    confirm = false
                    removed = true
                }
            )
        )
    }
    if (removed) {
        AppleDialog(
            title = "删除成功",
            message = "选中的收藏已被移除。",
            onDismiss = { removed = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { removed = false })
        )
    }
    hidden?.let {
        AppleDialog(
            title = "图片内容",
            message = it,
            onDismiss = { hidden = null },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { hidden = null })
        )
    }
}
