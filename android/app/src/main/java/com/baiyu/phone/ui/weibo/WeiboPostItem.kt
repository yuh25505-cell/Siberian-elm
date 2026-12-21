package com.baiyu.phone.ui.weibo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.data.weibo.WeiboComment
import com.baiyu.phone.data.weibo.WeiboPost
import com.baiyu.phone.ui.components.Avatar
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun WeiboPicture(path: String, modifier: Modifier) {
    AsyncImage(
        model = if (path.startsWith("http")) path else File(path),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(RoundedCornerShape(12.dp)),
    )
}

/** 一条微博，点评论可以回复，评论右边的 × 可以删除，“生成评论”让AI写一批评论。 */
@Composable
internal fun WeiboPostItem(
    post: WeiboPost,
    liked: Boolean,
    generating: Boolean,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onGenerate: () -> Unit,
    onReply: (WeiboComment) -> Unit,
    onDeleteComment: (WeiboComment) -> Unit,
    onDelete: () -> Unit,
) {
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
        if (post.imageUrl.isNotBlank()) WeiboPicture(post.imageUrl, Modifier.fillMaxWidth().height(220.dp))
        if (post.imageDescription.isNotBlank()) {
            Box(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) { Text(post.imageDescription, color = sub) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            Text(
                "${if (liked) "♥" else "♡"} ${post.baseLikesCount + post.likes.size}",
                color = if (liked) WeiboAccent else sub,
                modifier = Modifier.clickable { onLike() }.padding(8.dp),
            )
            Text(
                "评论 ${post.baseCommentsCount + post.comments.size}",
                color = sub,
                modifier = Modifier.clickable { onComment() }.padding(8.dp),
            )
            Text(
                if (generating) "生成中…" else "生成评论",
                color = if (generating) sub else WeiboAccent,
                modifier = Modifier.clickable(enabled = !generating) { onGenerate() }.padding(8.dp),
            )
        }
        post.comments.forEach {
            val who = if (it.replyToNickname.isBlank()) it.authorNickname else "${it.authorNickname} 回复 ${it.replyToNickname}"
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Text(
                    "$who：${it.text}",
                    color = main,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f).clickable { onReply(it) },
                )
                Text(
                    "×",
                    color = sub,
                    fontSize = 16.sp,
                    modifier = Modifier.clickable { onDeleteComment(it) }.padding(horizontal = 8.dp),
                )
            }
        }
    }
}
