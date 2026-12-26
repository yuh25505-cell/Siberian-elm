package com.baiyu.phone.ui.forum

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.forum.ForumComment
import com.baiyu.phone.data.forum.ForumPost
import com.baiyu.phone.data.forum.ForumStore
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.domain.forum.ForumCommentRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleDialogFrame
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.NameAvatar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val commentScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
private var commenting by mutableStateOf(false)

private fun deleteComment(store: ForumStore, postId: String, commentId: String) {
    val data = store.export()
    val posts = data.getJSONArray("posts")
    for (i in 0 until posts.length()) {
        val p = posts.getJSONObject(i)
        if (p.optString("id") != postId) continue
        val old = p.getJSONArray("comments")
        val kept = (0 until old.length()).map { old.getJSONObject(it) }.filter { it.optString("id") != commentId }
        p.put("comments", JSONArray(kept))
    }
    store.restore(data)
}

/** 帖子和评论的头像：自己用动态头像（和网页版一致），其他人按名字认。 */
@Composable
private fun AuthorAvatar(author: String, myName: String, myAvatar: String, size: Dp) {
    if (author == myName) Avatar(path = myAvatar, name = author, size = size) else NameAvatar(author, size)
}

/** 帖子详情：正文、评论楼层、底部写评论。点某条评论就是回复它。连载章节帖子顶部多一条追更栏。 */
@Composable
internal fun ForumPostScreen(post: ForumPost, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { ForumStore.get(app) }
    val runner = remember { ForumCommentRunner(store, ChatClient()) }
    val state by store.value.collectAsStateWithLifecycle()
    val spaceStore = remember { SpaceStore.get(app) }
    val space by spaceStore.value.collectAsStateWithLifecycle()
    val myName = space.nickname.ifBlank { "我" }
    var input by rememberSaveable { mutableStateOf("") }
    var replyTo by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<ForumNotice?>(null) }
    var sharing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<String?>(null) }
    BackHandler { onBack() }
    val series = if (post.seriesId.isBlank()) null else state.series.firstOrNull { it.id == post.seriesId }

    fun generate() {
        if (!app.apiSettings.config.value.ready) {
            error = "请先配置接口"
        } else if (!commenting) {
            commenting = true
            commentScope.launch {
                try {
                    val names = app.db.characterDao().list().filter { !it.isGroup }.map { it.name }
                    fun total() = store.value.value.posts.firstOrNull { it.id == post.id }?.comments?.size ?: 0
                    val before = total()
                    runner.generate(post.id, names, app.apiSettings.config.value)
                    notice = ForumNotice("召唤成功！", "已成功召唤 ${total() - before} 位豆友前来围观。")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    notice = forumFailure("生成失败", e)
                } finally {
                    commenting = false
                }
            }
        }
    }

    val main = MaterialTheme.colorScheme.onSurface
    val sub = MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = Green, fontSize = 32.sp, modifier = Modifier.clickable { onBack() })
            Spacer(Modifier.weight(1f))
            Text("转发", color = Green, modifier = Modifier.clickable { sharing = true }.padding(end = 18.dp))
            Text(if (commenting) "围观中…" else "叫人围观", color = Green, modifier = Modifier.clickable { generate() })
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(post.title, color = main, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AuthorAvatar(post.author, myName, space.avatar, 32.dp)
                        Column {
                            Text(post.author, color = sub)
                            Text(
                                SimpleDateFormat("yyyy/M/d HH:mm:ss", Locale.CHINA).format(Date(post.timestamp)),
                                color = sub,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    if (series != null) {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("连载：${series.title}", color = main, fontWeight = FontWeight.SemiBold)
                            Text(
                                "当前章：第${maxOf(post.chapterIndex, 1)}章 · CP：${series.pairing} · " + if (series.isFinished) "已完结" else "连载中",
                                color = sub,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiniButton(if (series.isFollowed) "已追更" else "追更", enabled = !series.isFollowed) {
                                    if (!app.apiSettings.config.value.ready) {
                                        error = "请先配置接口"
                                    } else {
                                        store.follow(series.id)
                                        if (!series.isFinished) writeNextChapter(app, series.id) { error = it }
                                    }
                                }
                                MiniButton(
                                    if (series.isFinished) "已完结" else if (seriesBusyId == series.id) "生成中…" else "追更第${series.lastChapterIndex + 1}章",
                                    primary = true,
                                    enabled = !series.isFinished && seriesBusyId == null,
                                ) { writeNextChapter(app, series.id) { error = it } }
                            }
                        }
                    }
                    Text(post.content, color = main, fontSize = 16.sp, lineHeight = 25.sp)
                    Text(post.categories.joinToString("  ") { "#$it" }, color = Green)
                    Text("评论 ${post.comments.size}", color = main, fontWeight = FontWeight.SemiBold)
                }
            }
            itemsIndexed(post.comments, key = { _, c -> c.id }) { index, c ->
                Column(Modifier.fillMaxWidth().clickable { if (c.author != myName) replyTo = c.author }.padding(vertical = 10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AuthorAvatar(c.author, myName, space.avatar, 34.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(c.author, color = sub, fontWeight = FontWeight.SemiBold)
                                Text("${index + 1}楼", color = sub, fontSize = 12.sp)
                            }
                            Text(c.content, color = main)
                        }
                        Text("×", color = sub, fontSize = 20.sp, modifier = Modifier.clickable { deleting = c.id }.padding(horizontal = 6.dp))
                    }
                    HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant)
                }
            }
        }
        replyTo?.let {
            Text("回复 @$it  ✕", color = Green, modifier = Modifier.clickable { replyTo = null }.padding(horizontal = 18.dp))
        }
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) { Field("发布你的评论", input, lines = 4) { input = it } }
            Text(
                "发送",
                color = Green,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable {
                    if (input.isNotBlank()) {
                        val text = replyTo?.let { "回复 @$it：${input.trim()}" } ?: input.trim()
                        store.addComments(
                            post.id,
                            listOf(ForumComment(UUID.randomUUID().toString(), myName, text, System.currentTimeMillis())),
                        )
                        input = ""
                        replyTo = null
                    } else {
                        notice = ForumNotice("评论内容不能为空！")
                    }
                }.padding(start = 14.dp),
            )
        }
    }

    if (sharing) ForumShareDialog(post) { sharing = false }
    deleting?.let { id ->
        AppleDialog(
            title = "删除评论",
            message = "确定要删除这条评论吗？",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    deleteComment(store, post.id, id)
                    deleting = null
                },
            ),
            onDismiss = { deleting = null },
        )
    }
    error?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }),
            onDismiss = { error = null },
        )
    }
    notice?.let { ForumNoticeDialog(it) { notice = null } }
}

/** 居中弹窗：自己发帖。分类写成 #标签。 */
@Composable
internal fun CreatePostDialog(
    groupId: String,
    onDismiss: () -> Unit,
    onBlank: () -> Unit = {},
    onCreate: (ForumPost) -> Unit,
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("取消", onClick = onDismiss),
            AppleAction("发布", AppleAction.Style.Bold) {
                if (title.isNotBlank() && content.isNotBlank()) {
                    onCreate(
                        ForumPost(
                            id = UUID.randomUUID().toString(),
                            groupId = groupId,
                            author = SpaceStore.get(app).value.value.nickname.ifBlank { "我" },
                            title = title.trim(),
                            content = content.trim(),
                            categories = Regex("#([^\\s#]+)").findAll(tags).map { it.groupValues[1] }.toList(),
                            timestamp = System.currentTimeMillis(),
                        )
                    )
                } else {
                    onBlank()
                }
            },
        ),
    ) {
        Text("发帖", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Field("标题", title) { title = it }
        Field("正文", content, lines = 6) { content = it }
        Field("#标签", tags) { tags = it }
    }
}
