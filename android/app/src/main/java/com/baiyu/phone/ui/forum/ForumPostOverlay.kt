package com.baiyu.phone.ui.forum

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.data.forum.ForumStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

/** 从聊天卡片直接打开帖子：整页盖在聊天上面，返回就回到聊天。帖子删掉了就弹窗提示。 */
@Composable
internal fun ForumPostOverlay(postId: String, onClose: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val store = remember { ForumStore.get(context) }
    val state by store.value.collectAsStateWithLifecycle()
    val post = state.posts.firstOrNull { it.id == postId }
    if (post == null) {
        AppleDialog(
            title = "帖子已删除",
            actions = listOf(AppleAction("好", AppleAction.Style.Bold, onClose)),
            onDismiss = onClose,
        )
        return
    }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // 弹出的整页有自己的状态栏，要跟着日间/夜间换图标颜色
        val view = LocalView.current
        val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let {
                val bars = WindowCompat.getInsetsController(it, view)
                bars.isAppearanceLightStatusBars = light
                bars.isAppearanceLightNavigationBars = light
            }
        }
        ForumPostScreen(post, onClose)
    }
}
