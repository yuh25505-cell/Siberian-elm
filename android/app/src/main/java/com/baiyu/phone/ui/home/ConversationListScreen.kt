package com.baiyu.phone.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.formatListTime
import com.baiyu.phone.data.entity.ConversationEntity
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.ScreenTopBar

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConversationListScreen(onOpenChat: (String) -> Unit, onOpenSettings: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: ConversationListViewModel = viewModel { ConversationListViewModel(app.repository) }
    val list by vm.conversations.collectAsStateWithLifecycle()

    var creating by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<ConversationEntity?>(null) }
    var renaming by remember { mutableStateOf<ConversationEntity?>(null) }
    var deleting by remember { mutableStateOf<ConversationEntity?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        ScreenTopBar(
            title = "",
            leading = { TextButton(onClick = onOpenSettings) { Text("设置", fontSize = 17.sp) } },
            trailing = { TextButton(onClick = { creating = true }) { Text("新建", fontSize = 17.sp) } }
        )
        Text(
            text = "白榆",
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
        )
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(list, key = { it.id }) { c ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onOpenChat(c.id) },
                            onLongClick = { menuFor = c }
                        )
                        .padding(start = 16.dp, top = 10.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(end = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            c.title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            formatListTime(c.updatedAt),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                    Text(
                        c.lastPreview,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp, end = 16.dp)
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
        Column(Modifier.navigationBarsPadding()) {}
    }

    if (creating) {
        AppleInputDialog(
            title = "新对话",
            initial = "",
            confirmText = "创建",
            onConfirm = { name ->
                creating = false
                vm.create(name, onOpenChat)
            },
            onDismiss = { creating = false }
        )
    }

    menuFor?.let { c ->
        AppleDialog(
            title = c.title,
            onDismiss = { menuFor = null },
            actions = listOf(
                AppleAction("重命名") { menuFor = null; renaming = c },
                AppleAction("删除", AppleAction.Style.Destructive) { menuFor = null; deleting = c },
                AppleAction("取消", AppleAction.Style.Bold) { menuFor = null }
            )
        )
    }

    renaming?.let { c ->
        AppleInputDialog(
            title = "重命名",
            initial = c.title,
            confirmText = "好",
            onConfirm = { name ->
                renaming = null
                vm.rename(c.id, name)
            },
            onDismiss = { renaming = null }
        )
    }

    deleting?.let { c ->
        AppleDialog(
            title = "删除这个对话？",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    deleting = null
                    vm.delete(c.id)
                }
            )
        )
    }
}
