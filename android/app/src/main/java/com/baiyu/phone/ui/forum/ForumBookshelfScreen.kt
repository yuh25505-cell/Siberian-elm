package com.baiyu.phone.ui.forum

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.baiyu.phone.data.forum.ForumSeries
import com.baiyu.phone.data.forum.ForumStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

/** 书架：追更过的连载，点“目录”看全部章节，点“阅读”打开对应帖子。 */
@Composable
internal fun ForumBookshelfScreen(onBack: () -> Unit, onOpenPost: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { ForumStore.get(app) }
    val state by store.value.collectAsStateWithLifecycle()
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var sharing by remember { mutableStateOf<ForumSeries?>(null) }
    BackHandler { if (detailId != null) detailId = null else onBack() }

    val main = MaterialTheme.colorScheme.onSurface
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    val card = MaterialTheme.colorScheme.surface
    val detail = state.series.firstOrNull { it.id == detailId }

    fun read(postId: String) {
        if (state.posts.any { it.id == postId }) onOpenPost(postId) else error = "这一章的帖子已经被删除了"
    }

    fun last(s: ForumSeries) = state.chapters.filter { it.seriesId == s.id }.maxByOrNull { it.index }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = Green, fontSize = 32.sp, modifier = Modifier.clickable { if (detail != null) detailId = null else onBack() }.padding(end = 14.dp))
            Text(
                detail?.title ?: "书架",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
        }
        if (detail == null) {
            val followed = state.series.filter { it.isFollowed }.sortedByDescending { maxOf(it.updatedAt, it.followedAt) }
            if (followed.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(top = 60.dp), contentAlignment = Alignment.TopCenter) {
                    Text("书架空空如也，去追更一部长篇吧！", color = sub)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(followed, key = { it.id }) { s ->
                        val l = last(s)
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(s.title, color = main, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text(s.pairing, color = Green)
                            Text(
                                (if (l != null) "最新：第${l.index}章 ${l.title}" else "尚无章节") + " · " + (if (s.isFinished) "已完结" else "连载中"),
                                color = sub,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiniButton("阅读", primary = true, enabled = l != null) { l?.let { read(it.postId) } }
                                MiniButton("目录") { detailId = s.id }
                                MiniButton(
                                    if (s.isFinished) "已完结" else if (seriesBusyId == s.id) "生成中…" else "追更",
                                    enabled = !s.isFinished && seriesBusyId == null,
                                ) { writeNextChapter(app, s.id) { error = it } }
                                MiniButton("分享", enabled = l != null) { sharing = s }
                            }
                        }
                    }
                }
            }
        } else {
            val chapters = state.chapters.filter { it.seriesId == detail.id }.sortedBy { it.index }
            val next = maxOf(detail.lastChapterIndex, chapters.size) + 1
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("CP：${detail.pairing}", color = main)
                        Text(
                            "状态：" + if (detail.isFinished) "已完结" else "已更新至第${maxOf(detail.lastChapterIndex, chapters.size)}章",
                            color = main,
                        )
                        Text("题材：${detail.type.ifBlank { "未设置" }} · 文风：${detail.style.ifBlank { "未设置" }}", color = main)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniButton(
                                if (detail.isFinished) "已完结" else if (seriesBusyId == detail.id) "生成中…" else "追更第${next}章",
                                primary = true,
                                enabled = !detail.isFinished && seriesBusyId == null,
                            ) { writeNextChapter(app, detail.id) { error = it } }
                            MiniButton("分享", enabled = chapters.isNotEmpty()) { sharing = detail }
                        }
                    }
                }
                items(chapters, key = { it.id }) { ch ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("第${ch.index}章 ${ch.title.replace(Regex("^第\\d+章\\s*"), "")}", color = main, fontWeight = FontWeight.SemiBold)
                        Text(ch.summary.ifBlank { "暂无摘要" }, color = sub)
                        MiniButton("阅读") { read(ch.postId) }
                    }
                }
            }
        }
    }

    sharing?.let { s ->
        SeriesShareDialog(s, state.chapters.filter { it.seriesId == s.id }) { sharing = null }
    }

    error?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }),
            onDismiss = { error = null },
        )
    }
}
