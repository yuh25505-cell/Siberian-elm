package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.ScreenTopBar

@Composable
fun ChatScreen(cid: String, onOpenApiSettings: () -> Unit, onOpenCharacter: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: ChatViewModel = viewModel(key = "chat-$cid") { ChatViewModel(app, cid) }
    val items = vm.messages.collectAsLazyPagingItems()
    val title by vm.title.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var needApi by remember { mutableStateOf(false) }

    LifecycleResumeEffect(cid) {
        AppState.openChatId = cid
        vm.markRead()
        onPauseOrDispose { if (AppState.openChatId == cid) AppState.openChatId = null }
    }

    LaunchedEffect(items.itemCount) {
        if (listState.firstVisibleItemIndex <= 2) listState.animateScrollToItem(0)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        ScreenTopBar(
            title = title,
            trailing = {
                TextButton(onClick = { onOpenCharacter(cid) }) { Text("设定", fontSize = 17.sp) }
            }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(
            state = listState,
            reverseLayout = true,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(count = items.itemCount, key = items.itemKey { it.id }) { index ->
                items[index]?.let { MessageBubble(it) }
            }
        }
        InputBar(
            busy = busy,
            onSend = { text -> if (vm.apiReady()) vm.send(text) else needApi = true },
            onStop = vm::stop
        )
    }

    if (needApi) {
        AppleDialog(
            title = "还没设置接口",
            onDismiss = { needApi = false },
            actions = listOf(
                AppleAction("取消") { needApi = false },
                AppleAction("去设置", AppleAction.Style.Bold) {
                    needApi = false
                    onOpenApiSettings()
                }
            )
        )
    }
}
