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
import androidx.room.withTransaction
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.forum.ForumPost
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleDialogFrame
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 把帖子转发到聊天：聊天里放一条可见的转载内容，再放一条只给AI看的要求评论的提示（和网页版一样）。 */
private suspend fun share(app: BaiyuApp, chat: CharacterEntity, post: ForumPost) {
    val now = System.currentTimeMillis()
    val short = if (post.content.length > 100) post.content.take(100) + "..." else post.content
    val shown = "[转载的帖子]\n《${post.title}》\n作者: ${post.author}\n$short"
    val who = if (chat.isGroup) "用户刚刚向群里转载了一个小组帖子。群里的成员们必须阅读，并按各自的人设发表评论或讨论。"
    else "用户刚刚向你分享了一个小组帖子。你必须按自己的人设对这个帖子发表评论。"
    val hint = "[系统指令：$who]\n--- 帖子开始 ---\n标题: ${post.title}\n作者: ${post.author}\n内容: ${post.content}\n--- 帖子结束 ---"
    app.db.withTransaction {
        app.db.messageDao().save(MessageEntity(newId(), chat.id, "user", shown, MessageStatus.DONE, now, MessageType.TEXT))
        app.db.messageDao().save(MessageEntity(newId(), chat.id, "user", hint, MessageStatus.DONE, now + 1, MessageType.HINT))
        app.db.characterDao().touch(chat.id, shown.take(60), now)
    }
}

/** 居中弹窗：选转发给谁，转发完提示一下。 */
@Composable
internal fun ForumShareDialog(post: ForumPost, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    var chats by remember { mutableStateOf<List<CharacterEntity>>(emptyList()) }
    var sentTo by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { chats = app.db.characterDao().all().first() }

    val done = sentTo
    if (done != null) {
        AppleDialog(
            title = "已转发给“$done”",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold, onClose)),
            onDismiss = onClose,
        )
        return
    }
    AppleDialogFrame(onDismiss = onClose, actions = listOf(AppleAction("取消", onClick = onClose))) {
        Text("转载帖子到", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Column(Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
            chats.forEach { c ->
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = !sending) {
                        sending = true
                        scope.launch {
                            share(app, c, post)
                            sentTo = c.name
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
