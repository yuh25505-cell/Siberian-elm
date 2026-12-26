package com.baiyu.phone.ui.forum

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.baiyu.phone.common.PendingChat
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.forum.ForumChapter
import com.baiyu.phone.data.forum.ForumPost
import com.baiyu.phone.data.forum.ForumSeries
import com.baiyu.phone.service.ReplyService
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialogFrame
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 往聊天里放一张分享卡片，再放一条只给AI看的提示。 */
private suspend fun send(app: BaiyuApp, chat: CharacterEntity, content: String, card: JSONObject, hint: String) {
    app.repository.addUserItem(chat.id, MessageType.KK_ITEM, content, card.toString())
    app.db.messageDao().save(
        MessageEntity(newId(), chat.id, "user", hint, MessageStatus.DONE, System.currentTimeMillis() + 1, MessageType.HINT)
    )
}

/** 转发帖子（和网页版一样要求对方用 forum_comment 指令评论，评论会写进帖子）。 */
private suspend fun sharePost(app: BaiyuApp, chat: CharacterEntity, post: ForumPost) {
    val short = if (post.content.length > 100) post.content.take(100) + "..." else post.content
    val name = if (chat.isGroup) "\"name\": \"成员本名\", " else ""
    val who = if (chat.isGroup) "用户刚刚向群里转载了一个小组帖子。群里的成员们必须阅读，并按各自的人设评论这个帖子、在群里讨论。"
    else "用户刚刚向你分享了一个小组帖子。你必须按自己的人设评论这个帖子，并在聊天里回应用户。"
    val hint = "[系统指令：$who 评论帖子用这个指令（放进 chatResponse 数组）: " +
        "{$name\"type\": \"forum_comment\", \"postId\": \"${post.id}\", \"commentText\": \"评论内容\"}]\n" +
        "--- 帖子开始 ---\n标题: ${post.title}\n作者: ${post.author}\n内容: ${post.content}\n--- 帖子结束 ---"
    val card = JSONObject().put("head", "【小组帖子】${post.title}").put("content", short).put("foot", "来自小组的分享")
        .put("postId", post.id)
    send(app, chat, "[转载的帖子]\n《${post.title}》\n作者: ${post.author}\n$short", card, hint)
}

/** 分享连载：卡片上是最新一章的摘要，AI能看到最新章节全文。 */
private suspend fun shareSeries(app: BaiyuApp, chat: CharacterEntity, series: ForumSeries, chapters: List<ForumChapter>) {
    val latest = chapters.maxByOrNull { it.index } ?: return
    val status = if (series.isFinished) "已完结" else "连载中"
    val title = latest.title.replace(Regex("^第\\d+章\\s*"), "")
    val summary = latest.summary.ifBlank { latest.content.take(100) }
    val content = "【连载分享】${series.title}\nCP：${series.pairing}\n状态：$status | 共${chapters.size}章\n" +
        "最新：第${latest.index}章 $title\n\n摘要：$summary"
    val card = JSONObject().put("book", true).put("head", series.title)
        .put("meta", "${series.pairing} · $status · 共${chapters.size}章")
        .put("content", summary).put("foot", "最新：第${latest.index}章 $title")
        .put("postId", latest.postId)
    val hint = "[系统指令] 请阅读用户分享的连载信息，并基于摘要与最新章节给出你的看法/建议。连载状态：$status。\n" +
        "最新章节全文：\n${latest.content}"
    send(app, chat, content, card, hint)
}

/** 居中弹窗：选分享给谁，分享完点“好”就跳进聊天让对方回复。 */
@Composable
private fun ChatPicker(
    title: String,
    result: (CharacterEntity) -> ForumNotice,
    onSend: suspend (BaiyuApp, CharacterEntity) -> Unit,
    onClose: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    var chats by remember { mutableStateOf<List<CharacterEntity>>(emptyList()) }
    var sentTo by remember { mutableStateOf<CharacterEntity?>(null) }
    var sending by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { chats = app.db.characterDao().all().first() }

    val done = sentTo
    if (done != null) {
        ForumNoticeDialog(result(done)) {
            onClose()
            if (app.apiSettings.config.value.ready) ReplyService.start(app, done.id)
            PendingChat.id = done.id
        }
        return
    }
    AppleDialogFrame(onDismiss = onClose, actions = listOf(AppleAction("取消", onClick = onClose))) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Column(Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
            chats.forEach { c ->
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = !sending) {
                        sending = true
                        scope.launch {
                            onSend(app, c)
                            sentTo = c
                        }
                    }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(c.avatarPath, c.name, 38.dp)
                    Text(c.name, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
    }
}

@Composable
internal fun ForumShareDialog(post: ForumPost, onClose: () -> Unit) {
    ChatPicker(
        "转载帖子到",
        { ForumNotice("转载成功", "已成功将帖子转载给“${it.name}”！") },
        { app, c -> sharePost(app, c, post) },
        onClose,
    )
}

@Composable
internal fun SeriesShareDialog(series: ForumSeries, chapters: List<ForumChapter>, onClose: () -> Unit) {
    ChatPicker(
        "分享书籍到",
        { ForumNotice("分享成功", "已将《${series.title}》分享给“${it.name}”。") },
        { app, c -> shareSeries(app, c, series, chapters) },
        onClose,
    )
}
