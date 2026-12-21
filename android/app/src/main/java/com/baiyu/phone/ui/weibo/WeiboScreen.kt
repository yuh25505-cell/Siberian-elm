package com.baiyu.phone.ui.weibo

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.weibo.WeiboComment
import com.baiyu.phone.data.weibo.WeiboPost
import com.baiyu.phone.data.weibo.WeiboProfile
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val Accent = Color(0xFFFF8200)
private const val PICK_AVATAR = 1
private const val PICK_COVER = 2
private const val PICK_POST = 3

/** 微博主页：顶部个人名片，下面是帖子流，右下角发微博。 */
@Composable
fun WeiboScreen() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val state by app.weibo.value.collectAsStateWithLifecycle()
    val profile = state.profile
    val myName = profile.nickname.ifBlank { "我" }
    var writing by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var commentOn by remember { mutableStateOf<Long?>(null) }
    var deleting by remember { mutableStateOf<Long?>(null) }
    var imageMenu by remember { mutableStateOf<Int?>(null) }
    var picking by remember { mutableIntStateOf(0) }
    var postImage by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val path = uri?.let { app.avatars.saveFromUri(it) } ?: return@rememberLauncherForActivityResult
        when (picking) {
            PICK_AVATAR -> app.weibo.updateProfile { it.copy(avatar = path) }
            PICK_COVER -> app.weibo.updateProfile { it.copy(background = path) }
            PICK_POST -> {
                if (postImage.isNotBlank()) app.avatars.delete(postImage)
                postImage = path
            }
        }
    }
    val pick: (Int) -> Unit = {
        picking = it
        picker.launch("image/*")
    }
    val closeWriting = {
        if (postImage.isNotBlank()) app.avatars.delete(postImage)
        postImage = ""
        writing = false
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                Header(
                    profile, myName,
                    onEdit = { editing = true },
                    onAvatar = { imageMenu = PICK_AVATAR },
                    onCover = { imageMenu = PICK_COVER },
                )
            }
            items(state.posts, key = { it.id }) { post ->
                PostItem(
                    post = post,
                    liked = myName in post.likes,
                    onLike = { app.weibo.toggleLike(post.id, myName) },
                    onComment = { commentOn = post.id },
                    onDelete = { deleting = post.id },
                )
                HorizontalDivider(thickness = 6.dp, color = MaterialTheme.colorScheme.surfaceVariant)
            }
        }
        Box(
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp)
                .size(56.dp).background(Accent, CircleShape).clickable { writing = true },
            contentAlignment = Alignment.Center,
        ) { Text("＋", color = Color.White, fontSize = 28.sp) }
    }

    if (writing) {
        FieldsDialog(
            "发微博",
            listOf("分享新鲜事" to "", "配图描述" to ""),
            closeWriting,
            extra = {
                if (postImage.isNotBlank()) Picture(postImage, Modifier.fillMaxWidth().height(140.dp))
                Text(
                    if (postImage.isBlank()) "添加图片" else "更换图片",
                    color = Accent,
                    modifier = Modifier.clickable { pick(PICK_POST) }.padding(4.dp),
                )
            },
        ) { v ->
            if (v[0].isNotBlank()) {
                val likes = (parseCount(profile.fansCount) * (0.1 + Math.random() * 0.1)).toInt()
                val now = System.currentTimeMillis()
                app.weibo.addPost(
                    WeiboPost(
                        id = now,
                        authorId = "user",
                        authorType = "user",
                        authorNickname = myName,
                        authorAvatar = profile.avatar,
                        content = v[0].trim(),
                        imageUrl = postImage,
                        imageDescription = v[1].trim(),
                        timestamp = now,
                        baseLikesCount = likes,
                        baseCommentsCount = (likes * (0.05 + Math.random() * 0.1)).toInt(),
                    )
                )
                postImage = ""
                writing = false
            }
        }
    }
    if (editing) {
        FieldsDialog(
            "编辑资料",
            listOf(
                "昵称" to profile.nickname,
                "职业" to profile.profession,
                "粉丝" to profile.fansCount,
                "关注" to profile.followingCount,
            ),
            { editing = false },
        ) { v ->
            app.weibo.updateProfile {
                it.copy(nickname = v[0].trim(), profession = v[1].trim(), fansCount = v[2].trim(), followingCount = v[3].trim())
            }
            editing = false
        }
    }
    commentOn?.let { id ->
        FieldsDialog("写评论", listOf("评论" to ""), { commentOn = null }) { v ->
            if (v[0].isNotBlank()) {
                app.weibo.addComment(
                    id,
                    WeiboComment(
                        id = UUID.randomUUID().toString(),
                        authorId = "user",
                        authorNickname = myName,
                        text = v[0].trim(),
                        timestamp = System.currentTimeMillis(),
                    ),
                )
                commentOn = null
            }
        }
    }
    imageMenu?.let { target ->
        val cover = target == PICK_COVER
        val current = if (cover) profile.background else profile.avatar
        AppleDialog(
            title = if (cover) "背景图" else "头像",
            actions = buildList {
                add(AppleAction("从相册选择") {
                    imageMenu = null
                    pick(target)
                })
                if (current.isNotBlank()) {
                    add(AppleAction("恢复默认", AppleAction.Style.Destructive) {
                        app.weibo.updateProfile { if (cover) it.copy(background = "") else it.copy(avatar = "") }
                        imageMenu = null
                    })
                }
                add(AppleAction("取消", AppleAction.Style.Bold) { imageMenu = null })
            },
            onDismiss = { imageMenu = null },
        )
    }
    deleting?.let { id ->
        AppleDialog(
            title = "删除这条微博？",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    app.weibo.deletePost(id)
                    deleting = null
                },
            ),
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun Picture(path: String, modifier: Modifier) {
    AsyncImage(
        model = if (path.startsWith("http")) path else File(path),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(RoundedCornerShape(12.dp)),
    )
}

@Composable
private fun Header(
    profile: WeiboProfile,
    name: String,
    onEdit: () -> Unit,
    onAvatar: () -> Unit,
    onCover: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(190.dp)) {
            Box(
                Modifier.fillMaxWidth().height(150.dp)
                    .background(Brush.linearGradient(listOf(Color(0xFFFFB340), Accent, Color(0xFFFF453A))))
                    .clickable { onCover() }
            ) {
                if (profile.background.isNotBlank()) {
                    AsyncImage(
                        model = File(profile.background),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Avatar(
                profile.avatar, name, 80.dp,
                Modifier.align(Alignment.BottomStart).padding(start = 16.dp)
                    .border(3.dp, MaterialTheme.colorScheme.background, CircleShape)
                    .clip(CircleShape).clickable { onAvatar() },
            )
            Text(
                "编辑资料",
                color = Accent,
                fontSize = 14.sp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp)
                    .border(1.dp, Accent, RoundedCornerShape(50)).clickable { onEdit() }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(name, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            if (profile.profession.isNotBlank()) {
                Text(profile.profession, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            }
            Text(
                "${profile.followingCount.ifBlank { "0" }} 关注    ${profile.fansCount.ifBlank { "0" }} 粉丝",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 15.sp,
            )
        }
        HorizontalDivider(thickness = 6.dp, color = MaterialTheme.colorScheme.surfaceVariant)
    }
}

@Composable
private fun PostItem(post: WeiboPost, liked: Boolean, onLike: () -> Unit, onComment: () -> Unit, onDelete: () -> Unit) {
    val main = MaterialTheme.colorScheme.onBackground
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(post.authorAvatar, post.authorNickname, 42.dp)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(post.authorNickname, color = main, fontWeight = FontWeight.SemiBold)
                Text(
                    SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(post.timestamp)),
                    color = sub, fontSize = 12.sp,
                )
            }
            Text("···", color = sub, fontSize = 20.sp, modifier = Modifier.clickable { onDelete() }.padding(8.dp))
        }
        Text(post.content, color = main, fontSize = 16.sp, lineHeight = 24.sp)
        if (post.imageUrl.isNotBlank()) Picture(post.imageUrl, Modifier.fillMaxWidth().height(220.dp))
        if (post.imageDescription.isNotBlank()) {
            Box(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) { Text(post.imageDescription, color = sub) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            Text(
                "${if (liked) "♥" else "♡"} ${post.baseLikesCount + post.likes.size}",
                color = if (liked) Accent else sub,
                modifier = Modifier.clickable { onLike() }.padding(8.dp),
            )
            Text(
                "评论 ${post.baseCommentsCount + post.comments.size}",
                color = sub,
                modifier = Modifier.clickable { onComment() }.padding(8.dp),
            )
        }
        post.comments.forEach {
            Text("${it.authorNickname}：${it.text}", color = main, fontSize = 14.sp)
        }
    }
}

/** 居中的编辑弹窗：fields 是“提示文字 to 初始内容”。 */
@Composable
private fun FieldsDialog(
    title: String,
    fields: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    extra: @Composable () -> Unit = {},
    onDone: (List<String>) -> Unit,
) {
    val values = remember { mutableStateListOf<String>().apply { addAll(fields.map { it.second }) } }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("取消", color = Accent, modifier = Modifier.clickable { onDismiss() }.padding(4.dp))
                    Text(
                        title,
                        modifier = Modifier.weight(1f).wrapContentWidth(),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "完成",
                        color = Accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onDone(values.toList()) }.padding(4.dp),
                    )
                }
                fields.forEachIndexed { i, f ->
                    OutlinedTextField(
                        value = values[i],
                        onValueChange = { values[i] = it },
                        placeholder = { Text(f.first) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 6,
                    )
                }
                extra()
            }
        }
    }
}

/** “1.2万”这种写法换成数字。 */
private fun parseCount(s: String): Double {
    val unit = when {
        s.endsWith("亿") -> 1e8
        s.endsWith("万") -> 1e4
        else -> 1.0
    }
    return (s.trimEnd('亿', '万').trim().toDoubleOrNull() ?: 0.0) * unit
}
