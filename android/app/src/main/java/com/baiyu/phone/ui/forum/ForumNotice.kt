package com.baiyu.phone.ui.forum

import androidx.compose.runtime.Composable
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

/** 论坛里的结果提示：标题加可选说明。 */
internal data class ForumNotice(val title: String, val message: String? = null)

@Composable
internal fun ForumNoticeDialog(notice: ForumNotice, onDismiss: () -> Unit) {
    AppleDialog(
        title = notice.title,
        message = notice.message,
        actions = listOf(AppleAction("好", AppleAction.Style.Bold) { onDismiss() }),
        onDismiss = onDismiss,
    )
}

/** 生成失败的统一说明，和网页版“发生了一个错误：”一致。 */
internal fun forumFailure(title: String, e: Exception) =
    ForumNotice(title, "发生了一个错误：\n${e.message ?: "未知错误"}")
