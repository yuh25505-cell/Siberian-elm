package com.baiyu.phone.ui.date

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

/** 约会里的提示弹窗。放在全局，弹出提示的那一页关掉了也照样看得到。 */
internal object DateNotice {
    var current by mutableStateOf<Pair<String, String?>?>(null)
        private set

    fun show(title: String, message: String? = null) {
        current = title to message
    }

    fun clear() {
        current = null
    }
}

@Composable
internal fun DateNoticeHost() {
    val notice = DateNotice.current ?: return
    AppleDialog(
        title = notice.first,
        message = notice.second,
        actions = listOf(AppleAction("好", AppleAction.Style.Bold) { DateNotice.clear() }),
        onDismiss = { DateNotice.clear() },
    )
}
