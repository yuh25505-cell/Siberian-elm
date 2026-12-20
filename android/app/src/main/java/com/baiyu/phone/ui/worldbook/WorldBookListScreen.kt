package com.baiyu.phone.ui.worldbook

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

    val sections = remember(books, cats) {
        val known = cats.map { it.id }.toSet()
        buildList<Pair<WorldBookCategoryEntity?, List<WorldBookEntity>>> {
            cats.forEach { c -> add(c to books.filter { it.categoryId == c.id }) }
            val rest = books.filter { it.categoryId !in known }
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
                    TextButton(onClick = { newCategory = true }) { Text("分类", fontSize = 17.sp) }
                    TextButton(onClick = { onOpenBook(com.baiyu.phone.common.NEW_ID) }) {
                        Text("新建", fontSize = 17.sp)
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
                    if (cat != null || cats.isNotEmpty()) {
                        item(key = "header-${cat?.id ?: "none"}") {
                            Text(
                                text = cat?.name ?: "未分类",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = { if (cat != null) menuFor = cat }
                                    )
                                    .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 6.dp)
                            )
                        }
                    }
                    items(list, key = { it.id }) { b ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { onOpenBook(b.id) }
                        ) {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text(
                                    b.name,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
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
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }
            }
        }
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
                AppleAction("删除分类", AppleAction.Style.Destructive) { menuFor = null; deleting = c },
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
}
