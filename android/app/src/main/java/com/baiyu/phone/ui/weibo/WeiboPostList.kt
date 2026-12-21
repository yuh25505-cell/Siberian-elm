package com.baiyu.phone.ui.weibo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.weibo.WeiboComment
import com.baiyu.phone.data.weibo.WeiboPost
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

/** 带点赞、评论、回复、生成评论、删除的微博列表，角色主页和关注页共用。header 放在最上面。 */
@Composable
internal fun WeiboPostList(posts: List<WeiboPost>, header: @Composable () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val state by app.weibo.value.collectAsStateWithLifecycle()
    val api by app.apiSettings.config.collectAsStateWithLifecycle()
    val myName = state.profile.nickname.ifBlank { "我" }
    var commentOn by remember { mutableStateOf<Pair<Long, WeiboComment?>?>(null) }
    var deleting by remember { mutableStateOf<Long?>(null) }
    var deletingComment by remember { mutableStateOf<Pair<Long, WeiboComment>?>(null) }
    var generatingId by remember { mutableStateOf<Long?>(null) }
    var notice by remember { mutableStateOf<Pair<String, String?>?>(null) }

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
        item { header() }
        if (posts.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    Text("还没有微博", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
