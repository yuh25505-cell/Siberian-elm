package com.baiyu.phone.ui.groups

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.domain.GroupActivity
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedSwitchRow
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider

/** 群设定里的“后台实时活动”，改了马上生效。 */
@Composable
internal fun GroupActivitySection(cid: String) {
    val context = LocalContext.current
    val store = remember { LookStore.get(context) }
    val looks by store.value.collectAsStateWithLifecycle()
    val seconds = GroupActivity.seconds(looks.picks, cid)
    var editing by remember { mutableStateOf(false) }

    GroupedList {
        GroupedSwitchRow("后台实时活动", seconds != null) {
            store.pick(GroupActivity.key(cid), if (it) "${GroupActivity.DEFAULT_SECONDS}" else "")
        }
        if (seconds != null) {
            RowDivider()
            GroupedValueRow("活动间隔", "$seconds 秒") { editing = true }
        }
    }

    if (editing) {
        AppleInputDialog(
            title = "活动间隔（秒）",
            initial = "${seconds ?: GroupActivity.DEFAULT_SECONDS}",
            confirmText = "保存",
            onConfirm = { text ->
                text.trim().toIntOrNull()?.let {
                    store.pick(GroupActivity.key(cid), "${it.coerceIn(GroupActivity.MIN_SECONDS, 86400)}")
                }
                editing = false
            },
            onDismiss = { editing = false }
        )
    }
}
