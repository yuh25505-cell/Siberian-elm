package com.baiyu.phone.ui.weibo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.domain.weibo.WeiboDiscoverRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
private fun avatarMap(): Map<String, String> {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val all by app.db.characterDao().all().collectAsStateWithLifecycle(emptyList())
    return remember(all) { all.filter { !it.isGroup }.associate { it.name to it.avatarPath } }
}

@Composable
private fun DiscoverHeader(
    title: String,
    action: String,
    enabled: Boolean,
    onAction: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Text("‹ 返回", color = WeiboAccent, modifier = Modifier.clickable { onBack() }.padding(end = 12.dp))
        }
        Text(
            title,
            modifier = Modifier.weight(1f),
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Text(
            action,
            color = if (enabled) WeiboAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clickable(enabled = enabled) { onAction() }.padding(4.dp),
        )
    }
}

/** AI调用的公用包装：没配接口提示、忙的时候不重复、出错弹提示。 */
@Composable
private fun rememberAi(
    onNotice: (String, String?) -> Unit,
): (success: String?, block: suspend (com.baiyu.phone.data.settings.ApiConfig) -> Unit) -> Unit {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val api by app.apiSettings.config.collectAsStateWithLifecycle()
    return { success, block ->
        if (!api.ready) {
            onNotice("请先配置接口", "到“API设置”里填好地址、密钥和模型。")
        } else {
            scope.launch {
                try {
                    block(api)
                    if (success != null) onNotice(success, null)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    onNotice("生成失败", e.message ?: "未知错误")
                }
            }
        }
    }
}

@Composable
private fun NoticeDialog(notice: Pair<String, String?>?, onClose: () -> Unit) {
    notice?.let { (title, text) ->
        AppleDialog(
            title = title,
            message = text,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { onClose() }),
            onDismiss = onClose,
        )
    }
}

/** 广场：AI一次生成一批路人微博。 */
@Composable
internal fun WeiboPlazaTab() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val runner = remember { WeiboDiscoverRunner(app.db, app.weibo, ChatClient()) }
    val state by app.weibo.value.collectAsStateWithLifecycle()
    val avatars = avatarMap()
    var busy by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<Pair<String, String?>?>(null) }
    val ai = rememberAi { t, m -> notice = t to m }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        DiscoverHeader("广场", if (busy) "生成中…" else "生成", !busy, { picking = true })
        val plaza = state.discover.plaza
        if (plaza.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("还没有内容", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(plaza) { i, post ->
                    WeiboFeedItem(post, "刚刚", avatars) { app.weibo.deleteFeedPost(null, i) }
                    HorizontalDivider(thickness = 6.dp, color = MaterialTheme.colorScheme.surfaceVariant)
                }
            }
        }
    }
    if (picking) {
        WeiboTargetDialog("生成广场", { picking = false }) { targets ->
            picking = false
            busy = true
            ai("广场生成完毕") { cfg ->
                try {
                    runner.plaza(targets, null, cfg)
                } finally {
                    busy = false
                }
            }
            if (!app.apiSettings.config.value.ready) busy = false
        }
    }
    NoticeDialog(notice) { notice = null }
}

/** 热搜榜：点一个话题进话题页，话题页的内容生成一次就存下来。 */
@Composable
internal fun WeiboHotTab() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val runner = remember { WeiboDiscoverRunner(app.db, app.weibo, ChatClient()) }
    val state by app.weibo.value.collectAsStateWithLifecycle()
    val avatars = avatarMap()
    var busy by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var topic by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<Pair<String, String?>?>(null) }
    val ai = rememberAi { t, m -> notice = t to m }
    val ready = app.apiSettings.config.value.ready

    val loadTopic: (String) -> Unit = { t ->
        busy = true
        ai(null) { cfg ->
            try {
                runner.topicFeed(t, cfg)
            } finally {
                busy = false
            }
        }
        if (!app.apiSettings.config.value.ready) busy = false
    }
    BackHandler(topic != null) { topic = null }

    val current = topic
    if (current == null) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            DiscoverHeader("热搜榜", if (busy) "生成中…" else "生成", !busy, { picking = true })
            val hot = state.discover.hot
            if (hot.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("还没有内容", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(hot) { i, item ->
                        Row(
                            Modifier.fillMaxWidth().clickable(enabled = !busy) {
                                topic = item.topic
                                if (state.discover.topicFeeds[item.topic] == null) loadTopic(item.topic)
                            }.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${i + 1}",
                                color = if (i < 3) WeiboAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(28.dp),
                            )
                            Text(item.topic, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                            if (item.tag.isNotBlank()) {
                                val c = when (item.tag) {
                                    "热" -> Color(0xFFFF3B30)
                                    "新" -> Color(0xFFFF9500)
                                    else -> Color(0xFF007AFF)
                                }
                                Text(
                                    item.tag,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                        .background(c, RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                            Text(item.heat, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                }
            }
        }
        if (picking) {
            WeiboTargetDialog("生成热搜和广场", { picking = false }) { targets ->
                picking = false
                busy = true
                ai("热搜榜和广场已经生成完毕") { cfg ->
                    try {
                        runner.hotAndPlaza(targets, cfg)
                    } finally {
                        busy = false
                    }
                }
                if (!ready) busy = false
            }
        }
    } else {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            DiscoverHeader(
                current, if (busy) "生成中…" else "重新生成", !busy,
                { loadTopic(current) }, onBack = { topic = null },
            )
            val feed = state.discover.topicFeeds[current]
            if (feed == null || feed.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(if (busy) "正在生成内容…" else "还没有内容", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(feed) { i, post ->
                        WeiboFeedItem(post, "热搜内容", avatars) { app.weibo.deleteFeedPost(current, i) }
                        HorizontalDivider(thickness = 6.dp, color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                }
            }
        }
    }
    NoticeDialog(notice) { notice = null }
}
