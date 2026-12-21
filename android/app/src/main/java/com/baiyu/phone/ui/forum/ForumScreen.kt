package com.baiyu.phone.ui.forum

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.forum.ForumGroup
import com.baiyu.phone.data.forum.ForumStore
import com.baiyu.phone.domain.forum.ForumRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleDialogFrame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.UUID

internal val Green = Color(0xFF2E9E5B)
private val forumScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
private var busy by mutableStateOf(false)

/** 圈子：两列小组卡片，点进去是帖子流，再点进帖子详情。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ForumScreen() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { ForumStore.get(app) }
    val runner = remember { ForumRunner(store, ChatClient()) }
    val state by store.value.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var postId by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val feed = rememberLazyListState()
    val group = state.groups.firstOrNull { it.id == openId }
    BackHandler(enabled = group != null) { openId = null }

    val post = state.posts.firstOrNull { it.id == postId }
    if (post != null) {
        ForumPostScreen(post) { postId = null }
        return
    }

    fun generate(id: String) {
        if (!app.apiSettings.config.value.ready) {
            error = "请先配置接口"
        } else if (!busy) {
            busy = true
            forumScope.launch {
                try {
                    runner.generate(id, app.apiSettings.config.value)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = e.message ?: "生成失败"
                } finally {
                    busy = false
                }
            }
        }
    }

    val main = MaterialTheme.colorScheme.onSurface
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    val card = MaterialTheme.colorScheme.surface

    @Composable
    fun pill(label: String, onClick: () -> Unit) = Text(
        label,
        color = Color.White,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(50)).background(Green)
            .clickable { onClick() }.padding(horizontal = 16.dp, vertical = 7.dp),
    )

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (group != null) {
                Text("‹", color = Green, fontSize = 32.sp, modifier = Modifier.clickable { openId = null }.padding(end = 14.dp))
            }
            Text(
                group?.name ?: "圈子",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = if (group == null) 32.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            if (group == null) {
                pill("＋") { creating = true }
            } else {
                pill("发帖") { writing = true }
                pill(if (busy) "生成中…" else "生成") { generate(group.id) }
            }
        }
        if (group == null) {
            LazyVerticalGrid(
                GridCells.Fixed(2),
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.groups, key = { it.id }) { g ->
                    Column(
                        Modifier.clip(RoundedCornerShape(22.dp)).background(card)
                            .combinedClickable(
                                onClick = { openId = g.id },
                                onLongClick = { confirm = "删除“${g.name}”和里面的帖子？" to { store.deleteGroup(g.id) } },
                            )
                            .padding(16.dp).heightIn(min = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GroupIcon(g)
                        Text(g.name, color = main, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        if (g.description.isNotBlank()) Text(g.description, color = sub, maxLines = 2)
                    }
                }
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = feed,
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.posts.filter { it.groupId == group.id }, key = { it.id }) { p ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(card)
                            .combinedClickable(
                                onClick = { postId = p.id },
                                onLongClick = { confirm = "删除这条帖子？" to { store.deletePost(p.id) } },
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(p.title, color = main, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text(p.content, color = main, maxLines = 3)
                        Text(p.categories.joinToString("  ") { "#$it" }, color = Green)
                        Row {
                            Text(p.author, color = sub, modifier = Modifier.weight(1f))
                            Text("💬 ${p.comments.size}", color = sub)
                        }
                    }
                }
            }
        }
    }

    if (creating) {
        CreateGroupDialog(onDismiss = { creating = false }) {
            store.saveGroup(it)
            creating = false
        }
    }
    if (writing && group != null) {
        CreatePostDialog(group.id, onDismiss = { writing = false }) {
            store.addPosts(listOf(it))
            writing = false
        }
    }
    confirm?.let { (title, ok) ->
        AppleDialog(
            title = title,
            actions = listOf(
                AppleAction("取消") { confirm = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    ok()
                    confirm = null
                },
            ),
            onDismiss = { confirm = null },
        )
    }
    error?.let {
        AppleDialog(
            title = it,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }),
            onDismiss = { error = null },
        )
    }
}

@Composable
private fun GroupIcon(g: ForumGroup) {
    val shape = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Green.copy(alpha = 0.15f))
    if (g.icon.startsWith("http") || g.icon.startsWith("data:")) {
        AsyncImage(model = g.icon, contentDescription = null, contentScale = ContentScale.Crop, modifier = shape)
    } else {
        Box(shape, contentAlignment = Alignment.Center) {
            Text(g.icon.ifBlank { g.name.take(1) }, color = Green, fontSize = 22.sp)
        }
    }
}

/** 居中弹窗：建小组。 */
@Composable
private fun CreateGroupDialog(onDismiss: () -> Unit, onCreate: (ForumGroup) -> Unit) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("") }
    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("取消", onClick = onDismiss),
            AppleAction("创建", AppleAction.Style.Bold) {
                if (name.isNotBlank()) {
                    onCreate(ForumGroup(UUID.randomUUID().toString(), name.trim(), desc.trim(), icon.trim()))
                }
            },
        ),
    ) {
        Text("创建新小组", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Field("小组名称", name) { name = it }
        Field("小组简介", desc) { desc = it }
        Field("封面图片链接", icon) { icon = it }
    }
}

@Composable
internal fun Field(hint: String, value: String, lines: Int = 1, onChange: (String) -> Unit) {
    Box(
        Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(10.dp),
    ) {
        if (value.isEmpty()) Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = lines == 1,
            maxLines = lines,
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
