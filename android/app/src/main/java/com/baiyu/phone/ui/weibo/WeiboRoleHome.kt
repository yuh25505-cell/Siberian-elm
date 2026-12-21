package com.baiyu.phone.ui.weibo

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.weibo.WeiboComment
import com.baiyu.phone.data.weibo.WeiboRole
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

/** 某个角色的微博主页：居中的名片，下面是它发过的微博。 */
@Composable
internal fun WeiboRoleHome(charId: String, charName: String, charAvatar: String, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val state by app.weibo.value.collectAsStateWithLifecycle()
    val api by app.apiSettings.config.collectAsStateWithLifecycle()
    val role = state.roles[charId] ?: WeiboRole()
    val name = role.nickname.ifBlank { charName }
    val myName = state.profile.nickname.ifBlank { "我" }
    val posts = state.posts.filter { it.authorId == charId }
    var editing by remember { mutableStateOf(false) }
    var commentOn by remember { mutableStateOf<Pair<Long, WeiboComment?>?>(null) }
    var deleting by remember { mutableStateOf<Long?>(null) }
    var deletingComment by remember { mutableStateOf<Pair<Long, WeiboComment>?>(null) }
    var generatingId by remember { mutableStateOf<Long?>(null) }
    var notice by remember { mutableStateOf<Pair<String, String?>?>(null) }
    val main = MaterialTheme.colorScheme.onBackground
    val sub = MaterialTheme.colorScheme.onSurfaceVariant

    val generate: (Long) -> Unit = { id ->
        if (!api.ready) {
            notice = "请先配置接口" to null
        } else if (generatingId == null) {
            generatingId = id
            scope.launch {
                try {
                    if (app.weiboComments.generate(id, api) == 0) notice = "没有生成出评论" to null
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

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        item {
            Column(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).statusBarsPadding()
                    .padding(bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "‹",
                    color = WeiboAccent,
                    fontSize = 32.sp,
                    modifier = Modifier.align(Alignment.Start).clickable { onBack() }.padding(horizontal = 18.dp),
                )
                Avatar(role.avatar.ifBlank { charAvatar }, name, 88.dp)
                Text(name, color = main, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                if (role.profession.isNotBlank()) Text(role.profession, color = sub)
                Text(
                    "编辑资料",
                    color = WeiboAccent,
                    modifier = Modifier.clickable { editing = true }
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(18.dp))
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }
        if (posts.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    Text("还没有微博", color = sub)
                }
            }
        }
        items(posts, key = { it.id }) { post ->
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

    if (editing) WeiboRoleEditor(charId, charName, charAvatar) { editing = false }
    commentOn?.let { (id, target) ->
        val title = if (target == null) "写评论" else "回复 ${target.authorNickname}"
        WeiboFieldsDialog(title, listOf("评论" to ""), { commentOn = null }) { v ->
            if (v[0].isNotBlank()) {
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

/** 居中弹窗：改角色的微博昵称、头像、职业、指令。 */
@Composable
private fun WeiboRoleEditor(charId: String, charName: String, charAvatar: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val role = app.weibo.value.value.roles[charId] ?: WeiboRole()
    var picked by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val path = uri?.let { app.avatars.saveFromUri(it) } ?: return@rememberLauncherForActivityResult
        if (picked.isNotEmpty()) app.avatars.delete(picked)
        picked = path
    }
    WeiboFieldsDialog(
        "微博资料",
        listOf("昵称" to role.nickname.ifBlank { charName }, "职业" to role.profession, "微博指令" to role.instruction),
        onDismiss = {
            if (picked.isNotEmpty()) app.avatars.delete(picked)
            onClose()
        },
        extra = {
            Row(
                Modifier.fillMaxWidth().clickable {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(picked.ifBlank { role.avatar.ifBlank { charAvatar } }, charName, 44.dp)
                Text("更换头像", color = WeiboAccent, modifier = Modifier.padding(start = 12.dp))
            }
        },
    ) { v ->
        app.weibo.setRole(charId, WeiboRole(v[0].trim(), picked.ifBlank { role.avatar }, v[1].trim(), v[2].trim()))
        onClose()
    }
}
