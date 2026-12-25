package com.baiyu.phone.ui.weibo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.weibo.FeedComment
import com.baiyu.phone.data.weibo.FeedPost
import com.baiyu.phone.domain.weibo.generateFeedComments
import com.baiyu.phone.domain.weibo.updateFeedPost
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 生成评论放在页面外面跑，帖子滑出屏幕也不会中断。 */
private val feedScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
private val generating = mutableStateListOf<String>()

/** 广场和热搜话题里的一条帖子：点赞、评论、生成评论、删除。avatars 是“角色名字 对应 头像”。 */
@Composable
internal fun WeiboFeedItem(
    post: FeedPost,
    stamp: String,
    avatars: Map<String, String>,
    onDelete: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val main = MaterialTheme.colorScheme.onBackground
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    val key = post.author + "\n" + post.content
    var writing by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<Pair<String, String?>?>(null) }
    val busy = key in generating
    var removing by remember { mutableStateOf<Int?>(null) }

    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WeiboAuthorAvatar(null, post.author, avatars[post.author].orEmpty())
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(post.author, color = main, fontWeight = FontWeight.SemiBold)
                Text(stamp, color = sub, fontSize = 12.sp)
            }
            Text("×", color = sub, fontSize = 20.sp, modifier = Modifier.clickable { onDelete() }.padding(8.dp))
        }
        Text(post.content, color = main, fontSize = 16.sp, lineHeight = 24.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            Text(
                "${if (post.liked) "♥" else "♡"} ${post.likes}",
                color = if (post.liked) WeiboAccent else sub,
                modifier = Modifier.clickable {
                    app.weibo.updateFeedPost(post) {
                        val like = !it.liked
                        it.copy(liked = like, likes = (it.likes + if (like) 1 else -1).coerceAtLeast(0))
                    }
                }.padding(8.dp),
            )
            Text("评论 ${post.comments}", color = sub, modifier = Modifier.clickable { writing = true }.padding(8.dp))
            Text(
                if (busy) "生成中…" else "生成评论",
                color = if (busy) sub else WeiboAccent,
                modifier = Modifier.clickable(enabled = !busy) {
                    val cfg = app.apiSettings.config.value
                    if (!cfg.ready) {
                        notice = "请先配置接口" to null
                    } else {
                        generating.add(key)
                        feedScope.launch {
                            try {
                                if (generateFeedComments(app.weibo, ChatClient(), post, cfg) == 0) {
                                    notice = "没有生成出评论" to null
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                notice = "生成失败" to (e.message ?: "未知错误")
                            } finally {
                                generating.remove(key)
                            }
                        }
                    }
                }.padding(8.dp),
            )
        }
        post.list.forEachIndexed { i, c ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${c.author}：${c.text}", color = main, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text("×", color = sub, fontSize = 16.sp, modifier = Modifier.clickable { removing = i }.padding(horizontal = 8.dp))
            }
        }
    }

    if (writing) {
        WeiboFieldsDialog("写评论", listOf("评论内容" to ""), { writing = false }) { values ->
            writing = false
            val text = values.first().trim()
            if (text.isNotEmpty()) {
                val myName = app.weibo.value.value.profile.nickname.ifBlank { "我" }
                app.weibo.updateFeedPost(post) {
                    it.copy(list = it.list + FeedComment(myName, text), comments = it.comments + 1)
                }
            }
        }
    }
    removing?.let { index ->
        AppleDialog(
            title = "删除这条评论？",
            actions = listOf(
                AppleAction("取消") { removing = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    app.weibo.updateFeedPost(post) {
                        it.copy(
                            list = it.list.filterIndexed { i, _ -> i != index },
                            comments = (it.comments - 1).coerceAtLeast(0),
                        )
                    }
                    removing = null
                },
            ),
            onDismiss = { removing = null },
        )
    }
    notice?.let { (title, message) ->
        AppleDialog(
            title = title,
            message = message,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null }),
            onDismiss = { notice = null },
        )
    }
}
