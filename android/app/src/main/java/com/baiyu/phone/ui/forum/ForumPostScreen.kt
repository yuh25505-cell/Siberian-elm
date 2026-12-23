package com.baiyu.phone.ui.forum

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.forum.ForumComment
import com.baiyu.phone.data.forum.ForumPost
import com.baiyu.phone.data.forum.ForumStore
import com.baiyu.phone.domain.forum.ForumCommentRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleDialogFrame
import com.baiyu.phone.ui.components.NameAvatar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.UUID

private val commentScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
private var commenting by mutableStateOf(false)

/** 帖子详情：正文、评论楼层、底部写评论。点某条评论就是回复它。连载章节帖子顶部多一条追更栏。 */
@Composable
internal fun ForumPostScreen(post: ForumPost, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { ForumStore.get(app) }
    val runner = remember { ForumCommentRunner(store, ChatClient()) }
    val state by store.value.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    var replyTo by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var sharing by remember { mutableStateOf(false) }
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
                    runner.generate(post.id, names, app.apiSettings.config.value)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = e.message ?: "生成失败"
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
                        NameAvatar(post.author, 32.dp)
                        Text(post.author, color = sub)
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
            items(post.comments, key = { it.id }) { c ->
                Column(Modifier.fillMaxWidth().clickable { replyTo = c.author }.padding(vertical = 10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NameAvatar(c.author, 34.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(c.author, color = sub, fontWeight = FontWeight.SemiBold)
                            Text(c.content, color = main)
                        }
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
                            listOf(ForumComment(UUID.randomUUID().toString(), "我", text, System.currentTimeMillis())),
                        )
                        input = ""
                        replyTo = null
                    }
                }.padding(start = 14.dp),
            )
        }
    }

    if (sharing) ForumShareDialog(post) { sharing = false }
    error?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }),
            onDismiss = { error = null },
        )
    }
}

/** 居中弹窗：自己发帖。分类写成 #标签。 */
@Composable
internal fun CreatePostDialog(groupId: String, onDismiss: () -> Unit, onCreate: (ForumPost) -> Unit) {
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
                            author = "我",
                            title = title.trim(),
                            content = content.trim(),
                            categories = Regex("#([^\\s#]+)").findAll(tags).map { it.groupValues[1] }.toList(),
                            timestamp = System.currentTimeMillis(),
                        )
                    )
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
