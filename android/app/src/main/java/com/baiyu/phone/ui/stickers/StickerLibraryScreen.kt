package com.baiyu.phone.ui.stickers

import androidx.compose.foundation.layout.size
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.StickerEntity
import com.baiyu.phone.data.entity.StickerKind
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.CategoryChips
import com.baiyu.phone.ui.components.ScreenTopBar
import com.baiyu.phone.ui.components.StickerImage

/**
 * 表情库页面。“我的表情”顶部有分类胶囊，其余两种是一整个格子墙。
 * 点一个表情弹出操作；右上角“添加”可以从相册上传、批量粘贴链接、新建分类。
 * “编辑”模式里可以多选，批量删除或移动分类。
 */
@Composable
fun StickerLibraryScreen(kind: String, cid: String) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: StickerLibraryViewModel = viewModel(key = "stickers-$kind-$cid") {
        StickerLibraryViewModel(app, kind, cid)
    }
    val stickers by vm.stickers.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val isUser = kind == StickerKind.USER

    val tabs = if (isUser) categories.map { it.id to it.name } + ("" to "未分类") else emptyList()
    var sel by remember { mutableStateOf<String?>(null) }
    val current = if (isUser) {
        sel?.takeIf { s -> tabs.any { it.first == s } } ?: tabs.first().first
    } else {
        ""
    }
    val shown = if (isUser) stickers.filter { it.categoryId == current } else stickers

    var addMenu by remember { mutableStateOf(false) }
    var bulk by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<String?>(null) }
    var newCategory by remember { mutableStateOf(false) }
    var action by remember { mutableStateOf<StickerEntity?>(null) }
    var renaming by remember { mutableStateOf<StickerEntity?>(null) }
    var moving by remember { mutableStateOf<StickerEntity?>(null) }
    var deleting by remember { mutableStateOf<StickerEntity?>(null) }
    var catMenu by remember { mutableStateOf<String?>(null) }
    var renamingCat by remember { mutableStateOf<String?>(null) }
    var deletingCat by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    var movingPicked by remember { mutableStateOf(false) }
    var deletingPicked by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(listOf<Uri>()) }
    var uploadIndex by remember { mutableStateOf(0) }
    var named by remember { mutableStateOf(listOf<Pair<Uri, String>>()) }
    var askStop by remember { mutableStateOf(false) }

    BackHandler(enabled = editing) { editing = false; picked = emptySet() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        uploading = uris
        uploadIndex = 0
        named = emptyList()
    }

    /** 起名结束：把已经起好名的存进去。 */
    fun finishUpload(done: List<Pair<Uri, String>>) {
        if (done.isNotEmpty()) vm.addUris(done.map { it.first }, current, done.map { it.second })
        uploading = emptyList()
        named = emptyList()
        askStop = false
    }

    /** 当前这张处理完，轮到下一张。 */
    fun nextUpload(done: List<Pair<Uri, String>>) {
        named = done
        askStop = false
        if (uploadIndex + 1 >= uploading.size) finishUpload(done) else uploadIndex++
    }

    val title = when (kind) {
        StickerKind.USER -> "我的表情"
        StickerKind.COMMON -> "AI通用表情"
        else -> "专属表情"
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        ScreenTopBar(
            title = title,
            trailing = {
                Row {
                    TextButton(onClick = { editing = !editing; picked = emptySet() }) {
                        Text(if (editing) "完成" else "编辑", fontSize = 17.sp)
                    }
                    if (!editing) TextButton(onClick = { addMenu = true }) { Text("添加", fontSize = 17.sp) }
                }
            }
        )
        if (isUser) {
            CategoryChips(
                tabs = tabs,
                current = current,
                onSelect = { sel = it },
                onLongPress = { if (it.isNotEmpty()) catMenu = it }
            )
        }
        Box(Modifier.weight(1f).fillMaxSize()) {
            if (shown.isEmpty()) {
                Text(
                    text = "还没有表情",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(shown, key = { it.id }) { s ->
                        Column(
                            modifier = Modifier.clickable {
                                if (editing) {
                                    picked = if (s.id in picked) picked - s.id else picked + s.id
                                } else {
                                    action = s
                                }
                            },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box {
                                StickerImage(s.source, 72.dp, Modifier.clip(RoundedCornerShape(12.dp)))
                                if (editing) {
                                    Text(
                                        if (s.id in picked) "●" else "○",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = 22.sp,
                                        modifier = Modifier.align(Alignment.TopEnd)
                                    )
                                }
                            }
                            Text(
                                text = s.name,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        if (editing) {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                if (isUser) {
                    TextButton(onClick = { movingPicked = true }, enabled = picked.isNotEmpty()) {
                        Text("移动到分类", fontSize = 17.sp)
                    }
                }
                TextButton(onClick = { deletingPicked = true }, enabled = picked.isNotEmpty()) {
                    Text(
                        "删除已选 (${picked.size})",
                        fontSize = 17.sp,
                        color = if (picked.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    uploading.getOrNull(uploadIndex)?.let { uri ->
        if (askStop) {
            AppleDialog(
                title = "确定要取消剩余表情的上传吗？",
                onDismiss = { nextUpload(named) },
                actions = listOf(
                    AppleAction("只跳过这一个") { nextUpload(named) },
                    AppleAction("取消剩余", AppleAction.Style.Destructive) { finishUpload(named) }
                )
            )
        } else {
            key(uploadIndex) {
                val fileName = remember {
                    runCatching {
                        app.contentResolver
                            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { if (it.moveToFirst()) it.getString(0) else null }
                    }.getOrNull().orEmpty().substringBeforeLast('.').ifBlank { "表情" }
                }
                AppleInputDialog(
                    title = "为表情命名 (${uploadIndex + 1}/${uploading.size})",
                    initial = fileName,
                    confirmText = "好",
                    preview = {
                        AsyncImage(
                            model = uri,
                            contentDescription = null,
                            modifier = Modifier.padding(top = 12.dp).size(96.dp)
                        )
                    },
                    onConfirm = { if (it.isNotBlank()) nextUpload(named + (uri to it.trim())) },
                    onDismiss = { askStop = true }
                )
            }
        }
    }

    if (movingPicked) {
        AppleChoiceDialog(
            title = "移动到",
            options = tabs,
            selected = emptySet(),
            multi = false,
            emptyText = "",
            onConfirm = { choice ->
                choice.firstOrNull()?.let { target ->
                    picked.forEach { vm.move(it, target) }
                    picked = emptySet()
                    editing = false
                }
                movingPicked = false
            },
            onDismiss = { movingPicked = false }
        )
    }

    if (deletingPicked) {
        AppleDialog(
            title = "删除选中的 ${picked.size} 个表情？",
            onDismiss = { deletingPicked = false },
            actions = listOf(
                AppleAction("取消") { deletingPicked = false },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    picked.forEach { vm.delete(it) }
                    picked = emptySet()
                    editing = false
                    deletingPicked = false
                }
            )
        )
    }

    if (addMenu) {
        AppleDialog(
            title = "添加",
            onDismiss = { addMenu = false },
            actions = buildList {
                add(AppleAction("从相册上传") { addMenu = false; picker.launch("image/*") })
                add(AppleAction("批量添加") { addMenu = false; bulk = true })
                if (isUser) add(AppleAction("新建分类") { addMenu = false; newCategory = true })
                add(AppleAction("取消", AppleAction.Style.Bold) { addMenu = false })
            }
        )
    }

    if (bulk) {
        AppleInputDialog(
            title = "批量添加（名称：链接，一行一个）",
            initial = "",
            confirmText = "添加",
            multiline = true,
            onConfirm = { text ->
                bulk = false
                vm.addLines(text, current) { r ->
                    report = buildString {
                        append("成功添加 ${r.ok} 个")
                        if (r.badLines.isNotEmpty()) append("\n第 ${r.badLines.joinToString("、")} 行格式不对")
                    }
                }
            },
            onDismiss = { bulk = false }
        )
    }

    report?.let { msg ->
        AppleDialog(
            title = "添加完成",
            message = msg,
            onDismiss = { report = null },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { report = null })
        )
    }

    if (newCategory) {
        AppleInputDialog(
            title = "新建分类",
            initial = "",
            confirmText = "好",
            onConfirm = { vm.addCategory(it.trim()); newCategory = false },
            onDismiss = { newCategory = false }
        )
    }

    action?.let { s ->
        AppleDialog(
            title = s.name,
            onDismiss = { action = null },
            actions = buildList {
                add(AppleAction("重命名") { renaming = s; action = null })
                if (isUser) add(AppleAction("移动到分类") { moving = s; action = null })
                add(AppleAction("删除", AppleAction.Style.Destructive) { deleting = s; action = null })
                add(AppleAction("取消", AppleAction.Style.Bold) { action = null })
            }
        )
    }

    renaming?.let { s ->
        AppleInputDialog(
            title = "重命名",
            initial = s.name,
            confirmText = "好",
            onConfirm = { vm.rename(s.id, it.trim()); renaming = null },
            onDismiss = { renaming = null }
        )
    }

    moving?.let { s ->
        AppleChoiceDialog(
            title = "移动到",
            options = tabs,
            selected = setOf(s.categoryId),
            multi = false,
            emptyText = "",
            onConfirm = { choice ->
                vm.move(s.id, choice.firstOrNull() ?: s.categoryId)
                moving = null
            },
            onDismiss = { moving = null }
        )
    }

    deleting?.let { s ->
        AppleDialog(
            title = "删除这个表情？",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) { vm.delete(s.id); deleting = null }
            )
        )
    }

    catMenu?.let { id ->
        AppleDialog(
            title = "分类",
            onDismiss = { catMenu = null },
            actions = listOf(
                AppleAction("重命名") { renamingCat = id; catMenu = null },
                AppleAction("删除分类", AppleAction.Style.Destructive) { deletingCat = id; catMenu = null },
                AppleAction("取消", AppleAction.Style.Bold) { catMenu = null }
            )
        )
    }

    renamingCat?.let { id ->
        AppleInputDialog(
            title = "重命名分类",
            initial = categories.firstOrNull { it.id == id }?.name.orEmpty(),
            confirmText = "好",
            onConfirm = { vm.renameCategory(id, it.trim()); renamingCat = null },
            onDismiss = { renamingCat = null }
        )
    }

    deletingCat?.let { id ->
        AppleDialog(
            title = "删除这个分类？",
            onDismiss = { deletingCat = null },
            actions = listOf(
                AppleAction("仅删除分类") {
                    vm.deleteCategory(id)
                    if (sel == id) sel = null
                    deletingCat = null
                },
                AppleAction("删除分类和里面的表情", AppleAction.Style.Destructive) {
                    vm.deleteCategoryWithStickers(id)
                    if (sel == id) sel = null
                    deletingCat = null
                },
                AppleAction("取消", AppleAction.Style.Bold) { deletingCat = null }
            )
        )
    }
}
