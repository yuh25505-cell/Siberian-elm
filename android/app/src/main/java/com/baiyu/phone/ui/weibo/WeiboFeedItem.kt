package com.baiyu.phone.ui.weibo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.weibo.FeedPost
import com.baiyu.phone.ui.components.Avatar

/** 广场和热搜话题里的一条帖子：只看，可以删掉。avatars 是“角色名字 对应 头像”。 */
@Composable
internal fun WeiboFeedItem(
    post: FeedPost,
    stamp: String,
    avatars: Map<String, String>,
    onDelete: () -> Unit,
) {
    val main = MaterialTheme.colorScheme.onBackground
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(avatars[post.author].orEmpty(), post.author, 42.dp)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(post.author, color = main, fontWeight = FontWeight.SemiBold)
                Text(stamp, color = sub, fontSize = 12.sp)
            }
            Text("×", color = sub, fontSize = 20.sp, modifier = Modifier.clickable { onDelete() }.padding(8.dp))
        }
        Text(post.content, color = main, fontSize = 16.sp, lineHeight = 24.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            Text("♡ ${post.likes}", color = sub, modifier = Modifier.padding(8.dp))
            Text("评论 ${post.comments}", color = sub, modifier = Modifier.padding(8.dp))
        }
        post.list.forEach {
            Text("${it.author}：${it.text}", color = main, fontSize = 14.sp)
        }
    }
}
