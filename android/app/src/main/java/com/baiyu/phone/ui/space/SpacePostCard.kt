package com.baiyu.phone.ui.space

import com.baiyu.phone.ui.chat.current
import com.baiyu.phone.ui.chat.corner
import com.baiyu.phone.ui.chat.borderModifier
import com.baiyu.phone.ui.chat.CardText
import com.baiyu.phone.domain.template.CardStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.common.formatListTime
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.favorite.FavoriteStore
import com.baiyu.phone.data.space.ME
import com.baiyu.phone.data.space.PostType
import com.baiyu.phone.data.space.SpaceComment
import com.baiyu.phone.data.space.SpacePost
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.Avatar

/** 一条动态：头像名字、内容、点赞评论。 */
@Composable
fun SpacePostCard(
    post: SpacePost,
    name: String,
    avatar: String,
    me: String,
    busy: Boolean,
    onReact: () -> Unit,
    onEdit: () -> Unit,
    onSummon: () -> Unit,
    look: CardStyle = CardStyle()
) {
    val context = LocalContext.current
    val store = SpaceStore.get(context)
    val colors = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    var revealed by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    var replyTo by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf<SpaceComment?>(null) }
    val liked = ME in post.likes
    val keepText = listOf(post.text, if (post.type == PostType.TEXT_IMAGE) post.desc else "")
        .filter { it.isNotBlank() }.joinToString("\n")

    val shape = look.corner(16)

    CardText(look.text?.current()) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .background(look.fill?.current() ?: colors.surface)
            .then(look.borderModifier(shape))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(avatar, name, 40.dp)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(formatListTime(post.at), fontSize = 12.sp, color = colors.onSurfaceVariant)
            }
            Text("⋯", fontSize = 22.sp, modifier = Modifier.clickable { menu = true }.padding(horizontal = 8.dp))
        }
        if (post.text.isNotBlank()) Text(post.text, fontSize = 16.sp, lineHeight = 23.sp)
        if (post.type == PostType.IMAGE && post.image.isNotBlank()) {
            if (post.more.isEmpty()) {
                AsyncImage(
                    imageModel(post.image), null,
                    Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf(post.image) + post.more).forEach {
                        AsyncImage(
                            imageModel(it), null,
                            Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
        }
        if (post.type == PostType.TEXT_IMAGE) {
            Text(
                if (revealed) post.desc else "🖼  图片",
                fontSize = 15.sp,
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant)
                    .clickable { revealed = !revealed }
                    .padding(horizontal = 16.dp, vertical = 28.dp)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Text(
                if (liked) "♥ 已赞" else "♡ 赞",
                color = if (liked) colors.error else colors.primary,
                modifier = Modifier.clickable {
                    store.updatePost(post.id) { it.copy(likes = if (liked) it.likes - ME else it.likes + ME) }
                }
            )
            if (post.commentsOn) {
                Text("评论", color = colors.primary, modifier = Modifier.clickable { replyTo = "" })
            }
        }
        if (post.likes.isNotEmpty()) {
            Text(
                "♥ " + post.likes.joinToString("、") { if (it == ME) me else it },
                fontSize = 13.sp,
                color = colors.onSurfaceVariant
            )
        }
        if (post.commentsOn) {
            post.comments.forEach { c ->
                val head = c.name + if (c.replyTo.isBlank()) "" else " 回复 ${c.replyTo}"
                Text(
                    "$head：${c.text}",
                    fontSize = 14.sp,
                    modifier = Modifier.fillMaxWidth().clickable { picked = c }
                )
            }
        }
    }
    }

    replyTo?.let { target ->
        AppleInputDialog(
            title = if (target.isBlank()) "评论" else "回复 $target",
            initial = "",
            confirmText = "发送",
            multiline = true,
            onConfirm = { v ->
                if (v.isNotBlank()) {
                    store.updatePost(post.id) {
                        it.copy(comments = it.comments + SpaceComment(newId(), me, v.trim(), target))
                    }
                }
                replyTo = null
            },
            onDismiss = { replyTo = null }
        )
    }

    picked?.let { c ->
        AppleDialog(
            title = c.name,
            onDismiss = { picked = null },
            actions = listOf(
                AppleAction("回复") { replyTo = c.name; picked = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.updatePost(post.id) { p -> p.copy(comments = p.comments.filter { it.id != c.id }) }
                    picked = null
                },
                AppleAction("取消", AppleAction.Style.Bold) { picked = null }
            )
        )
    }

    if (copied) {
        AppleDialog(
            title = "复制成功",
            onDismiss = { copied = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { copied = false })
        )
    }

    if (menu) {
        AppleDialog(
            title = name,
            onDismiss = { menu = false },
            actions = listOfNotNull(
                if (busy) null else AppleAction("让好友来看看") { menu = false; onReact() },
                if (busy || !post.commentsOn) null else AppleAction("召唤NPC评论") { menu = false; onSummon() },
                if (keepText.isBlank()) null else AppleAction("收藏") {
                    menu = false
                    FavoriteStore.get(context).add("来自动态", name, keepText)
                },
                AppleAction("编辑") { menu = false; onEdit() },
                AppleAction("复制内容") {
                    menu = false
                    clipboard.setText(AnnotatedString(post.text.ifBlank { post.desc }.ifBlank { "（无文字内容）" }))
                    copied = true
                },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    menu = false
                    store.update { s -> s.copy(posts = s.posts.filter { it.id != post.id }) }
                },
                AppleAction("取消", AppleAction.Style.Bold) { menu = false }
            )
        )
    }
}
