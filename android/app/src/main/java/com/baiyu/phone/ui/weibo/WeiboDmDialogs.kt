package com.baiyu.phone.ui.weibo

import androidx.compose.runtime.Composable
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

/** 私信页要二次确认的操作：确认后做 [ok]，再弹出 [done] 提示（没有就不弹）。 */
internal data class WeiboConfirm(
    val title: String,
    val message: String,
    val okText: String = "删除",
    val done: String? = null,
    val ok: () -> Unit,
)

/** 弹窗提示：标题加可选说明。 */
internal data class WeiboNotice(val title: String, val message: String? = null)

@Composable
internal fun WeiboConfirmDialog(
    confirm: WeiboConfirm,
    onNotice: (WeiboNotice) -> Unit,
    onDismiss: () -> Unit,
) {
    AppleDialog(
        title = confirm.title,
        message = confirm.message,
        actions = listOf(
            AppleAction("取消") { onDismiss() },
            AppleAction(confirm.okText, AppleAction.Style.Destructive) {
                confirm.ok()
                onDismiss()
                confirm.done?.let { onNotice(WeiboNotice(it)) }
            },
        ),
        onDismiss = onDismiss,
    )
}

@Composable
internal fun WeiboNoticeDialog(notice: WeiboNotice, onDismiss: () -> Unit) {
    AppleDialog(
        title = notice.title,
        message = notice.message,
        actions = listOf(AppleAction("好", AppleAction.Style.Bold) { onDismiss() }),
        onDismiss = onDismiss,
    )
}
