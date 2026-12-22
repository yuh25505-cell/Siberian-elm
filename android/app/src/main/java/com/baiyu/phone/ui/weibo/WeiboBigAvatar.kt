package com.baiyu.phone.ui.weibo

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.FramedAvatar
import com.baiyu.phone.ui.look.FramePickerDialog

/** 主页大头像：长按换头像框，和帖子头像用同一个框。owner 是角色编号，我自己是 user。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WeiboBigAvatar(
    owner: String,
    path: String,
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { LookStore.get(app) }
    val looks by store.value.collectAsStateWithLifecycle()
    val key = "weibo:$owner"
    val frame = looks.picks[key].orEmpty()
    var picking by remember { mutableStateOf(false) }

    Box(modifier.combinedClickable(onClick = onClick, onLongClick = { picking = true })) {
        FramedAvatar(path, name, size, frame)
    }

    if (picking) {
        FramePickerDialog(
            avatar = path,
            name = name,
            current = frame,
            onDone = {
                store.pick(key, it)
                picking = false
            },
            onCancel = { picking = false }
        )
    }
}
