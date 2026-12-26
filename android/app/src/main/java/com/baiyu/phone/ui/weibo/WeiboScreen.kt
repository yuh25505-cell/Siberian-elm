package com.baiyu.phone.ui.weibo

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.weibo.WeiboComment
import com.baiyu.phone.data.weibo.WeiboPost
import com.baiyu.phone.domain.weibo.WeiboActionRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

private const val PICK_AVATAR = 1
private const val PICK_COVER = 2
private const val PICK_POST = 3

/** “我的微博”页签：顶部个人名片，下面是帖子流，右下角发微博和角色行动。 */
@Composable
internal fun WeiboMineTab() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val actions = remember { WeiboActionRunner(app.db, app.weibo, ChatClient()) }
    val state by app.weibo.value.collectAsStateWithLifecycle()
    val api by app.apiSettings.config.collectAsStateWithLifecycle()
    val profile = state.profile
    val myName = profile.nickname.ifBlank { "我" }
    var writing by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var acting by remember { mutableStateOf(false) }
    var following by remember { mutableStateOf(false) }
    var actBusy by remember { mutableStateOf(false) }
    var commentOn by remember { mutableStateOf<Pair<Long, WeiboComment?>?>(null) }
    var deleting by remember { mutableStateOf<Long?>(null) }
    var deletingComment by remember { mutableStateOf<Pair<Long, WeiboComment>?>(null) }
    var generatingId by remember { mutableStateOf<Long?>(null) }
    var notice by remember { mutableStateOf<Pair<String, String?>?>(null) }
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
    val generate: (Long) -> Unit = { id ->
        if (!api.ready) {
            notice = "请先配置接口" to "到“API设置”里填好地址、密钥和模型。"
        } else if (generatingId == null) {
            generatingId = id
            scope.launch {
                try {
                    val n = app.weiboComments.generate(id, api)
                    notice = if (n > 0) "成功生成了 $n 条新评论" to null else "AI没有生成有效的评论" to null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    notice = "生成失败" to (e.message ?: "未知错误")
                } finally {
                    generatingId = null
                }
            }
        }
    }
    val act: (String, String, String) -> Unit = { charId, type, hint ->
        if (!api.ready) {
            notice = "请先配置接口" to "到“API设置”里填好地址、密钥和模型。"
        } else if (!actBusy) {
            actBusy = true
            scope.launch {
                try {
                    notice = "操作成功" to actions.run(charId, type, hint, api)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    notice = "操作失败" to (e.message ?: "未知错误")
                } finally {
                    actBusy = false
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                WeiboHeader(
                    profile, myName,
                    onEdit = { editing = true },
                    onAvatar = { imageMenu = PICK_AVATAR },
                    onCover = { imageMenu = PICK_COVER },
                    onFollowing = { following = true },
                )
            }
            items(state.posts, key = { it.id }) { post ->
                WeiboPostItem(
                    post = post,
                    liked = myName in post.likes,
                    generating = generatingId == post.id,
                    onLike = { app.weibo.toggleLike(post.id, myName) },
                    onComment = { commentOn = post.id to null },
                    onGenerate = { generate(post.id) },
                    onReply = { commentOn = post.id to it },
                    onDeleteComment = { deletingComment = post.id to it },
                    onDelete = { deleting = post.id },
                )
                HorizontalDivider(thickness = 6.dp, color = MaterialTheme.colorScheme.surfaceVariant)
            }
        }
        Row(
            Modifier.align(Alignment.BottomEnd).padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.height(40.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp))
                    .clickable(enabled = !actBusy) { acting = true }.padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { Text(if (actBusy) "行动中…" else "角色行动", color = WeiboAccent) }
            Box(
                Modifier.size(56.dp).background(WeiboAccent, CircleShape).clickable { writing = true },
                contentAlignment = Alignment.Center,
            ) { Text("＋", color = Color.White, fontSize = 28.sp) }
        }
    }

    if (acting) {
        WeiboActionDialog({ acting = false }) { id, type, hint ->
            acting = false
            act(id, type, hint)
        }
    }
    if (following) WeiboFollowingList { following = false }
    if (writing) {
        WeiboFieldsDialog(
            "发微博",
            listOf("分享新鲜事" to "", "配图描述" to ""),
            closeWriting,
            extra = {
                if (postImage.isNotBlank()) WeiboPicture(postImage, Modifier.fillMaxWidth().height(140.dp))
                Text(
                    if (postImage.isBlank()) "添加图片" else "更换图片",
                    color = WeiboAccent,
                    modifier = Modifier.clickable { pick(PICK_POST) }.padding(4.dp),
                )
            },
        ) { v ->
            val text = v[0].trim()
            val desc = v[1].trim()
            if (postImage.isNotBlank() && desc.isEmpty()) {
                notice = "为了让AI能看懂图片，请务必填写图片描述哦！" to null
            } else if (text.isEmpty() && postImage.isBlank() && desc.isEmpty()) {
                notice = "微博内容不能为空哦！" to null
            } else {
                val likes = (parseCount(profile.fansCount) * (0.1 + Math.random() * 0.1)).toInt()
                val now = System.currentTimeMillis()
                app.weibo.addPost(
                    WeiboPost(
                        id = now,
                        authorId = "user",
                        authorType = "user",
                        authorNickname = myName,
                        authorAvatar = profile.avatar,
                        content = text,
                        imageUrl = postImage,
                        imageDescription = desc,
                        timestamp = now,
                        baseLikesCount = likes,
                        baseCommentsCount = (likes * (0.05 + Math.random() * 0.1)).toInt(),
                    )
                )
                postImage = ""
                writing = false
                notice = "微博发布成功！" to null
            }
        }
    }
    if (editing) {
        WeiboFieldsDialog(
            "编辑资料",
            listOf(
                "昵称" to profile.nickname,
                "职业" to profile.profession,
                "粉丝" to profile.fansCount,
            ),
            { editing = false },
        ) { v ->
            app.weibo.updateProfile {
                it.copy(nickname = v[0].trim(), profession = v[1].trim(), fansCount = v[2].trim())
            }
            editing = false
        }
    }
    commentOn?.let { (id, target) ->
        val title = if (target == null) "写评论" else "回复 ${target.authorNickname}"
        WeiboFieldsDialog(title, listOf("评论" to ""), { commentOn = null }) { v ->
            if (v[0].isBlank()) {
                notice = "评论内容不能为空！" to null
            } else {
                app.weibo.addComment(
                    id,
                    WeiboComment(
                        id = UUID.randomUUID().toString(),
                        authorId = "user",
                        authorNickname = myName,
                        text = v[0].trim(),
                        timestamp = System.currentTimeMillis(),
                        replyToId = target?.id.orEmpty(),
                        replyToNickname = target?.authorNickname.orEmpty(),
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
    deletingComment?.let { (postId, comment) ->
        AppleDialog(
            title = "删除这条评论？",
            actions = listOf(
                AppleAction("取消") { deletingComment = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    app.weibo.deleteComment(postId, comment.id)
                    deletingComment = null
                    notice = "评论已删除。" to null
                },
            ),
            onDismiss = { deletingComment = null },
        )
    }
    notice?.let { (title, text) ->
        AppleDialog(
            title = title,
            message = text,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null }),
            onDismiss = { notice = null },
        )
    }
}
