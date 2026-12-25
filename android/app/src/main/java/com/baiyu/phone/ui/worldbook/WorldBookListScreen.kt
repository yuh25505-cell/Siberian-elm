package com.baiyu.phone.ui.worldbook

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.WorldBookCategoryEntity
import com.baiyu.phone.data.entity.WorldBookEntity
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.ScreenTopBar
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WorldBookListScreen(onOpenBook: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: WorldBookListViewModel = viewModel { WorldBookListViewModel(app.worldBooks) }
    val books by vm.books.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()

    var newCategory by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<WorldBookCategoryEntity?>(null) }
    var renaming by remember { mutableStateOf<WorldBookCategoryEntity?>(null) }
    var deleting by remember { mutableStateOf<WorldBookCategoryEntity?>(null) }
    var deletingAll by remember { mutableStateOf<WorldBookCategoryEntity?>(null) }
    var deletingBook by remember { mutableStateOf<WorldBookEntity?>(null) }
    // 分类默认收起，这里记的是点开了的
    var opened by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var editing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<Pair<String, String>?>(null) }
    val scope = rememberCoroutineScope()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    val name = app.contentResolver
                        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { if (it.moveToFirst()) it.getString(0) else null }.orEmpty()
                    name to app.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
                }.getOrNull()
            }
            if (file == null) notice = "导入失败" to "这个文件读不出来。"
            else vm.importBooks(file.first, file.second) { title, text -> notice = title to text }
        }
    }

    BackHandler(enabled = editing) { editing = false; selected = emptySet() }

    val sections = remember(books, cats) {
        val known = cats.map { it.id }.toSet()
        val collator = Collator.getInstance(Locale.CHINA)
        val sorted = books.sortedWith { a, b -> collator.compare(a.name, b.name) }
        buildList<Pair<WorldBookCategoryEntity?, List<WorldBookEntity>>> {
            cats.forEach { c -> add(c to sorted.filter { it.categoryId == c.id }) }
            val rest = sorted.filter { it.categoryId !in known }
            if (rest.isNotEmpty()) add(null to rest)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        ScreenTopBar(
            title = "世界书",
            trailing = {
                Row {
                    TextButton(onClick = { editing = !editing; selected = emptySet() }) {
                        Text(if (editing) "完成" else "编辑", fontSize = 17.sp)
                    }
                    if (!editing) {
                        TextButton(onClick = { picker.launch("*/*") }) { Text("导入", fontSize = 17.sp) }
                        TextButton(onClick = { newCategory = true }) { Text("分类", fontSize = 17.sp) }
                        TextButton(onClick = { onOpenBook(com.baiyu.phone.common.NEW_ID) }) {
                            Text("新建", fontSize = 17.sp)
                        }
                    }
                }
            }
        )
        if (books.isEmpty() && cats.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("还没有世界书", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                sections.forEach { (cat, list) ->
                    val key = cat?.id ?: "none"
                    val headed = cat != null || cats.isNotEmpty()
                    val open = !headed || key in opened
                    if (headed) {
                        item(key = "header-$key") {
                            Text(
                                text = (if (open) "▾  " else "▸  ") + (cat?.name ?: "未分类"),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            opened = ArrayList(if (open) opened - key else opened + key)
                                        },
                                        onLongClick = { if (cat != null) menuFor = cat }
                                    )
                                    .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 6.dp)
                            )
                        }
                    }
                    items(if (open) list else emptyList(), key = { it.id }) { b ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .combinedClickable(
                                    onClick = {
                                        if (editing) {
                                            selected = if (b.id in selected) selected - b.id else selected + b.id
                                        } else {
                                            onOpenBook(b.id)
                                        }
                                    },
                                    onLongClick = { if (!editing) deletingBook = b }
                                )
                        ) {
                            Row(
                                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (editing) {
                                    Text(
                                        if (b.id in selected) "●" else "○",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = 22.sp,
                                        modifier = Modifier.padding(end = 12.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        b.name,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        b.content,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }
            }
        }
        if (editing && selected.isNotEmpty()) {
            TextButton(
                onClick = { confirmDelete = true },
                modifier = Modifier.align(Alignment.CenterHorizontally).navigationBarsPadding()
            ) {
                Text("删除 (${selected.size})", fontSize = 17.sp, color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (confirmDelete) {
        AppleDialog(
            title = "确认删除",
            message = "确定要永久删除选中的 ${selected.size} 本世界书吗？此操作不可恢复。",
            onDismiss = { confirmDelete = false },
            actions = listOf(
                AppleAction("取消") { confirmDelete = false },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    confirmDelete = false
                    val count = selected.size
                    vm.deleteBooks(selected) { notice = "删除成功" to "$count 本世界书已删除。" }
                    selected = emptySet()
                    editing = false
                }
            )
        )
    }

    deletingBook?.let { b ->
        AppleDialog(
            title = "删除世界书",
            message = "确定要删除《${b.name}》吗？此操作不可撤销。",
            onDismiss = { deletingBook = null },
            actions = listOf(
                AppleAction("取消") { deletingBook = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    deletingBook = null
                    vm.deleteBooks(setOf(b.id)) {}
                }
            )
        )
    }

    notice?.let { (title, text) ->
        AppleDialog(
            title = title,
            message = text,
            onDismiss = { notice = null },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { notice = null })
        )
    }

    if (newCategory) {
        AppleInputDialog(
            title = "新分类",
            initial = "",
            confirmText = "创建",
            onConfirm = { name -> newCategory = false; vm.createCategory(name) },
            onDismiss = { newCategory = false }
        )
    }

    menuFor?.let { c ->
        AppleDialog(
            title = c.name,
            onDismiss = { menuFor = null },
            actions = listOf(
                AppleAction("重命名") { menuFor = null; renaming = c },
                AppleAction("仅删除分类", AppleAction.Style.Destructive) { menuFor = null; deleting = c },
                AppleAction("删除分类和里面的书", AppleAction.Style.Destructive) { menuFor = null; deletingAll = c },
                AppleAction("取消", AppleAction.Style.Bold) { menuFor = null }
            )
        )
    }

    renaming?.let { c ->
        AppleInputDialog(
            title = "重命名",
            initial = c.name,
            confirmText = "好",
            onConfirm = { name -> renaming = null; vm.renameCategory(c.id, name) },
            onDismiss = { renaming = null }
        )
    }

    deleting?.let { c ->
        AppleDialog(
            title = "删除这个分类？",
            message = "里面的世界书会保留",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    deleting = null
                    vm.deleteCategory(c.id)
                }
            )
        )
    }

    deletingAll?.let { c ->
        AppleDialog(
            title = "删除分类和里面的书？",
            message = "“${c.name}”和里面的所有世界书会永久删除，无法恢复。",
            onDismiss = { deletingAll = null },
            actions = listOf(
                AppleAction("取消") { deletingAll = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    deletingAll = null
                    vm.deleteCategoryWithBooks(c.id)
                }
            )
        )
    }
}
