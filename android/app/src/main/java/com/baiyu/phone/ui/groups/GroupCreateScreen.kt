package com.baiyu.phone.ui.groups

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog

/** 建群：整页选联系人，选够 2 个点“完成”，输入群名后建群并进入群聊。 */
@Composable
fun GroupCreateScreen(onClose: () -> Unit, onCreated: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: GroupCreateViewModel = viewModel { GroupCreateViewModel(app) }
    val list by vm.candidates.collectAsStateWithLifecycle()

    var naming by remember { mutableStateOf(false) }
    var tooFew by remember { mutableStateOf(false) }

    ContactPickerPage(
        people = list,
        picked = vm.picked,
        emptyText = "还没有可以拉进群的联系人哦~",
        onToggle = vm::toggle,
        onCancel = onClose,
        onDone = { if (vm.picked.size < 2) tooFew = true else naming = true }
    )

    if (naming) {
        AppleInputDialog(
            title = "设置群名",
            message = "请输入群聊的名字",
            initial = "我们的群聊",
            confirmText = "确定",
            onConfirm = { name ->
                naming = false
                vm.create(name, onCreated)
            },
            onDismiss = { naming = false }
        )
    }

    if (tooFew) {
        AppleDialog(
            title = "提示",
            message = "创建群聊至少需要选择2个联系人。",
            onDismiss = { tooFew = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { tooFew = false })
        )
    }
}
