package com.baiyu.phone.ui.weibo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar

/** 关注页：上面一排是关注的角色（点进主页），下面是所有不是我发的微博。 */
@Composable
internal fun WeiboFollowingTab() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by app.db.characterDao().all().collectAsStateWithLifecycle(emptyList())
    val state by app.weibo.value.collectAsStateWithLifecycle()
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var clearing by remember { mutableStateOf(false) }
    var listing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val followingCount = weiboFollowing().size
    val chars = all.filter { !it.isGroup }
    val main = MaterialTheme.colorScheme.onBackground

    val current = chars.firstOrNull { it.id == opened }
    if (current != null) {
        BackHandler { opened = null }
        WeiboRoleHome(current.id, current.name, current.avatarPath) { opened = null }
        return
    }

    val posts = state.posts.filter { it.authorId != "user" }
    WeiboPostList(posts) {
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "关注 $followingCount ›",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = main,
                    modifier = Modifier.weight(1f).clickable { listing = true },
                )
                if (posts.isNotEmpty()) {
                    Text("清空动态", color = WeiboAccent, modifier = Modifier.clickable { clearing = true }.padding(4.dp))
                }
            }
            LazyRow(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(chars, key = { it.id }) { c ->
                    val role = state.roles[c.id]
                    val name = role?.nickname.orEmpty().ifBlank { c.name }
                    Column(
                        Modifier.width(60.dp).clickable { opened = c.id },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Avatar(role?.avatar.orEmpty().ifBlank { c.avatarPath }, name, 54.dp)
                        Text(name, color = main, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    if (listing) WeiboFollowingList { listing = false }

    if (clearing) {
        AppleDialog(
            title = "确认清空",
            message = "将永久删除所有不是你发布的微博。",
            actions = listOf(
                AppleAction("取消") { clearing = false },
                AppleAction("清空", AppleAction.Style.Destructive) {
                    val count = posts.size
                    posts.forEach { app.weibo.deletePost(it.id) }
                    clearing = false
                    message = "已成功清空 $count 条动态！"
                },
            ),
            onDismiss = { clearing = false },
        )
    }
    message?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }),
            onDismiss = { message = null },
        )
    }
}
