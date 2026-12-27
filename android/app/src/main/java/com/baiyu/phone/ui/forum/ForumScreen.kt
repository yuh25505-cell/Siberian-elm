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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.domain.forum.FanficRequest
import com.baiyu.phone.domain.forum.FanficRunner
import com.baiyu.phone.domain.forum.ForumRunner
import com.baiyu.phone.domain.forum.PublicFigure
import com.baiyu.phone.domain.forum.SpecialGroupRunner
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

/** 名字叫这个的小组，“生成”会打开同人文创作弹窗，和网页版一致。 */
private const val FANFIC_GROUP = "同人文小组"
private const val DREAM_GROUP = "梦角小组"
private const val ENTERTAINMENT_GROUP = "娱乐小组"

private const val NEED_API = "请先在API设置中配置好才能生成内容哦！"

/** 删除确认弹窗的内容。 */
private data class ForumConfirm(val title: String, val message: String, val action: () -> Unit)

/** 小组里现在有几条帖子、几条评论，用来算这次生成了多少。 */
private fun tally(store: ForumStore, groupId: String): Pair<Int, Int> {
    val posts = store.value.value.posts.filter { it.groupId == groupId }
    return posts.size to posts.sumOf { it.comments.size }
}

/** 圈子：两列小组卡片，点进去是帖子流，再点进帖子详情；首页右上“书架”看追更的连载。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ForumScreen() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { ForumStore.get(app) }
    val runner = remember { ForumRunner(store, ChatClient()) }
    val state by store.value.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var postId by rememberSaveable { mutableStateOf<String?>(null) }
    var shelf by rememberSaveable { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<ForumConfirm?>(null) }
    var notice by remember { mutableStateOf<ForumNotice?>(null) }
    var menuGroup by remember { mutableStateOf<ForumGroup?>(null) }
    var editGroup by remember { mutableStateOf<ForumGroup?>(null) }
    var filtering by remember { mutableStateOf(false) }
    var globalFilter by remember { mutableStateOf<List<String>>(emptyList()) }
    var groupFilters by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var fanficChars by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    val feed = rememberLazyListState()
    val group = state.groups.firstOrNull { it.id == openId }
    BackHandler(enabled = group != null) { openId = null }

    val post = state.posts.firstOrNull { it.id == postId }
    if (post != null) {
        ForumPostScreen(post) { postId = null }
        return
    }
    if (shelf && group == null) {
        ForumBookshelfScreen(onBack = { shelf = false }, onOpenPost = { postId = it })
        return
    }

    fun generated(name: String, groupId: String, before: Pair<Int, Int>) {
        val after = tally(store, groupId)
        notice = ForumNotice(
            "生成成功！",
            "已为${name}生成了 ${after.first - before.first} 条新帖子和 ${after.second - before.second} 条评论。",
        )
    }

    fun generate(g: ForumGroup) {
        if (!app.apiSettings.config.value.ready) {
            notice = ForumNotice(NEED_API)
        } else if (!busy) {
            busy = true
            forumScope.launch {
                try {
                    val before = tally(store, g.id)
                    runner.generate(g.id, app.apiSettings.config.value)
                    generated("“${g.name}”小组", g.id, before)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    notice = forumFailure("生成失败", e)
                } finally {
                    busy = false
                }
            }
        }
    }

    fun startFanfic(groupId: String, req: FanficRequest) {
        if (busy) return
        busy = true
        forumScope.launch {
            try {
                val fanfic = FanficRunner(store, ChatClient())
                val oldSeries = store.value.value.series.map { it.id }.toSet()
                val before = tally(store, groupId)
                if (req.long) {
                    fanfic.startLong(groupId, req, app.apiSettings.config.value)
                    val title = store.value.value.series.firstOrNull { it.id !in oldSeries }?.title ?: "新连载"
                    notice = ForumNotice("创作完成！", "已生成连载《$title》的第一章，打开帖子即可追更。")
                } else {
                    fanfic.generateShort(groupId, req, app.apiSettings.config.value)
                    val count = tally(store, groupId).first - before.first
                    notice = ForumNotice("创作完成！", "已成功为你创作了 $count 篇新的同人故事。")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = forumFailure("创作失败", e)
            } finally {
                busy = false
            }
        }
    }

    fun special(g: ForumGroup) {
        if (!app.apiSettings.config.value.ready) {
            notice = ForumNotice(NEED_API)
            return
        }
        if (busy) return
        busy = true
        forumScope.launch {
            try {
                val cfg = app.apiSettings.config.value
                val chars = app.db.characterDao().list().filter { !it.isGroup }
                val sp = SpecialGroupRunner(store, ChatClient())
                val wb = app.weibo.value.value
                if (g.name == DREAM_GROUP) {
                    if (chars.isEmpty()) {
                        notice = ForumNotice("还没有任何角色，无法发布梦境哦。")
                    } else {
                        val c = chars.random()
                        sp.generateDream(
                            g.id, c.name, c.aiPersona,
                            SpaceStore.get(app).value.value.nickname.ifBlank { "我" },
                            "一个普通的、温柔的人。", cfg,
                        )
                        notice = ForumNotice("发布成功！", "“${c.name}”发布了一条新的梦境。")
                    }
                } else {
                    val figures = chars.map {
                        val r = wb.roles[it.id]
                        PublicFigure(
                            it.name, r?.profession?.ifBlank { null } ?: "艺人",
                            (r?.instruction?.ifBlank { null } ?: it.aiPersona).take(150),
                        )
                    }
                    val before = tally(store, g.id)
                    sp.generateEntertainment(g.id, figures, wb.discover.hot.map { it.topic }, cfg)
                    generated("娱乐小组", g.id, before)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = forumFailure("生成失败", e)
            } finally {
                busy = false
            }
        }
    }

    fun onGenerate(g: ForumGroup) {
        if (g.name == DREAM_GROUP || g.name == ENTERTAINMENT_GROUP) {
            special(g)
        } else if (g.name != FANFIC_GROUP) {
            generate(g)
        } else if (!app.apiSettings.config.value.ready) {
            notice = ForumNotice("请先配置API！")
        } else if (!busy) {
            forumScope.launch {
                val chars = app.db.characterDao().list().filter { !it.isGroup }.map { it.name to it.aiPersona }
                if (chars.isEmpty()) notice = ForumNotice("同人创作至少需要两个角色") else fanficChars = chars
            }
        }
    }

    val main = MaterialTheme.colorScheme.onSurface
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    val card = MaterialTheme.colorScheme.surface

    val activeFilter = if (group == null) globalFilter else groupFilters[group.id].orEmpty()
    val visibleGroups = if (globalFilter.isEmpty()) state.groups
    else state.groups.filter { g -> g.categories.any { it in globalFilter } }
    val groupPosts = if (group == null) emptyList() else state.posts.filter { it.groupId == group.id }
    val visiblePosts = if (activeFilter.isEmpty()) groupPosts
    else groupPosts.filter { p -> p.categories.any { it in activeFilter } }
    val filterOptions = if (group == null) state.groups.flatMap { it.categories }.distinct().sorted()
    else groupPosts.flatMap { it.categories }.distinct().sorted()

    @Composable
    fun pill(label: String, tint: Boolean = false, onClick: () -> Unit) = Text(
        label,
        color = if (tint) Green else Color.White,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(50))
            .background(if (tint) Green.copy(alpha = 0.15f) else Green)
            .clickable { onClick() }.padding(horizontal = 14.dp, vertical = 7.dp),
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
            pill(if (activeFilter.isEmpty()) "筛选" else "筛选·${activeFilter.size}", tint = activeFilter.isEmpty()) {
                filtering = true
            }
            if (group == null) {
                pill("书架", tint = true) { shelf = true }
                pill("＋") { creating = true }
            } else {
                pill("发帖") { writing = true }
                pill(if (busy) "生成中…" else if (group.name == FANFIC_GROUP) "创作" else "生成") { onGenerate(group) }
            }
        }
        if (group == null) {
            if (visibleGroups.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(top = 60.dp), contentAlignment = Alignment.TopCenter) {
                    Text(
                        if (globalFilter.isNotEmpty()) "没有找到符合筛选条件的小组哦" else "还没有任何小组，点击右上角“＋”创建一个吧！",
                        color = sub,
                    )
                }
            } else {
                LazyVerticalGrid(
                    GridCells.Fixed(2),
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(visibleGroups, key = { it.id }) { g ->
                        Column(
                            Modifier.clip(RoundedCornerShape(22.dp)).background(card)
                                .combinedClickable(
                                    onClick = { openId = g.id },
                                    onLongClick = { menuGroup = g },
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
            }
        } else {
            if (visiblePosts.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(top = 60.dp), contentAlignment = Alignment.TopCenter) {
                    Text(
                        if (activeFilter.isNotEmpty()) "没有找到符合筛选条件的帖子哦" else "这个小组还没有帖子",
                        color = sub,
                    )
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = feed,
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(visiblePosts, key = { it.id }) { p ->
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(card)
                                .combinedClickable(
                                    onClick = { postId = p.id },
                                    onLongClick = {
                                        confirm = ForumConfirm(
                                            "删除帖子",
                                            "确定要删除帖子《${p.title}》吗？此操作将同时删除帖子下的所有评论，且无法恢复。",
                                        ) {
                                            store.deletePost(p.id)
                                            notice = ForumNotice("删除成功", "帖子及其所有评论已被删除。")
                                        }
                                    },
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
    }

    if (creating) {
        CreateGroupDialog(
            onDismiss = { creating = false },
            onBlank = { notice = ForumNotice("小组名称不能为空！") },
        ) {
            store.saveGroup(it)
            creating = false
            notice = ForumNotice("小组“${it.name}”创建成功！")
        }
    }
    if (writing && group != null) {
        CreatePostDialog(
            group.id,
            onDismiss = { writing = false },
            onBlank = { notice = ForumNotice("帖子标题和内容都不能为空哦！") },
        ) {
            store.addPosts(listOf(it))
            writing = false
            notice = ForumNotice("帖子发布成功！")
        }
    }
    fanficChars?.let { chars ->
        if (group != null) {
            FanficDialog(chars, onDismiss = { fanficChars = null }) { req ->
                fanficChars = null
                startFanfic(group.id, req)
            }
        }
    }
    menuGroup?.let { g ->
        AppleDialog(
            title = "操作小组“${g.name}”",
            actions = listOf(
                AppleAction("编辑小组信息") {
                    editGroup = g
                    menuGroup = null
                },
                AppleAction("删除小组", AppleAction.Style.Destructive) {
                    confirm = ForumConfirm(
                        "确认删除",
                        "确定要删除小组“${g.name}”吗？此操作将同时删除该小组内的【所有帖子和评论】，且无法恢复！",
                    ) {
                        store.deleteGroup(g.id)
                        notice = ForumNotice("小组“${g.name}”及其所有内容已删除。")
                    }
                    menuGroup = null
                },
                AppleAction("取消") { menuGroup = null },
            ),
            onDismiss = { menuGroup = null },
        )
    }
    editGroup?.let { g ->
        EditGroupDialog(
            g,
            onDismiss = { editGroup = null },
            onBlank = { notice = ForumNotice("小组名称不能为空！") },
        ) {
            store.saveGroup(it)
            editGroup = null
            notice = ForumNotice("小组信息已更新！")
        }
    }
    if (filtering) {
        FilterDialog(
            options = filterOptions,
            selected = activeFilter,
            onDismiss = { filtering = false },
        ) { picked ->
            if (group == null) globalFilter = picked else groupFilters = groupFilters + (group.id to picked)
            filtering = false
        }
    }
    confirm?.let { c ->
        AppleDialog(
            title = c.title,
            message = c.message,
            actions = listOf(
                AppleAction("取消") { confirm = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    confirm = null
                    c.action()
                },
            ),
            onDismiss = { confirm = null },
        )
    }
    notice?.let { ForumNoticeDialog(it) { notice = null } }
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
private fun CreateGroupDialog(onDismiss: () -> Unit, onBlank: () -> Unit, onCreate: (ForumGroup) -> Unit) {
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
                } else {
                    onBlank()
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

/** 居中弹窗：改小组的名称、简介、封面、世界观、分类标签（#标签 用空格隔开）。 */
@Composable
private fun EditGroupDialog(g: ForumGroup, onDismiss: () -> Unit, onBlank: () -> Unit, onSave: (ForumGroup) -> Unit) {
    var name by remember { mutableStateOf(g.name) }
    var desc by remember { mutableStateOf(g.description) }
    var icon by remember { mutableStateOf(g.icon) }
    var world by remember { mutableStateOf(g.worldview) }
    var cats by remember { mutableStateOf(g.categories.joinToString(" ") { "#$it" }) }
    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("取消", onClick = onDismiss),
            AppleAction("保存", AppleAction.Style.Bold) {
                if (name.isNotBlank()) {
                    val tags = Regex("#(\\S+)").findAll(cats).map { it.groupValues[1] }.distinct().toList()
                    onSave(g.copy(name = name.trim(), description = desc.trim(), icon = icon.trim(), worldview = world.trim(), categories = tags))
                } else {
                    onBlank()
                }
            },
        ),
    ) {
        Text("编辑小组信息", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
            Field("小组名称", name) { name = it }
            Field("小组简介", desc) { desc = it }
            Field("封面图片链接或表情", icon) { icon = it }
            Field("小组世界观", world, lines = 5) { world = it }
            Field("分类标签，例如 #日常 #吐槽", cats) { cats = it }
        }
    }
}

/** 居中弹窗：勾选要看的分类，不勾就是全部显示。 */
@Composable
private fun FilterDialog(
    options: List<String>,
    selected: List<String>,
    onDismiss: () -> Unit,
    onApply: (List<String>) -> Unit,
) {
    var picked by remember { mutableStateOf(selected) }
    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("清除") { onApply(emptyList()) },
            AppleAction("确定", AppleAction.Style.Bold) { onApply(picked) },
        ),
    ) {
        Text("按分类筛选", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        if (options.isEmpty()) {
            Text("当前没有任何可用的分类标签", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
        } else {
            Column(Modifier.padding(top = 8.dp).heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                options.forEach { c ->
                    val on = c in picked
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { picked = if (on) picked - c else picked + c }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(c, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        Text(if (on) "✓" else "", color = Green, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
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
