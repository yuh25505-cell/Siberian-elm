package com.baiyu.phone.ui.groups

import com.baiyu.phone.ui.chat.ChatLookSection
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.characters.ChatHistorySection
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.FieldBlock
import com.baiyu.phone.ui.components.FieldRow
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar
import com.baiyu.phone.ui.look.AvatarLookDialog

/**
 * 群设定页：最上面是群头像和群名，接着是“群成员”入口（进去管成员、群主管理员、禁言、头衔），
 * 最下面是我在群里的名字、设定、记忆条数、回复条数。删群会连聊天记录一起删，但成员角色本身不受影响。
 */
@Composable
fun GroupEditScreen(
    id: String,
    onClose: () -> Unit,
    onDeleted: () -> Unit,
    onOpenStickers: (String) -> Unit,
    onOpenMembers: (String) -> Unit
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: GroupEditViewModel = viewModel(key = "group-edit-$id") { GroupEditViewModel(app, id) }
    val memberCount by vm.memberCount.collectAsStateWithLifecycle()

    var confirmDelete by remember { mutableStateOf(false) }
    var showLook by remember { mutableStateOf(false) }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.pickAvatar(uri)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        ScreenTopBar(
            title = "群设定",
            leading = { TextButton(onClick = onClose) { Text("取消", fontSize = 17.sp) } },
            trailing = {
                TextButton(onClick = { vm.save(onClose) }) {
                    Text("保存", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
        ) {
            Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                Avatar(
                    path = vm.avatarPath,
                    name = vm.name,
                    size = 88.dp,
                    modifier = Modifier.clickable { avatarPicker.launch("image/*") }
                )
            }
            GroupedList {
                FieldRow("群名", vm.name) { vm.name = it }
            }
            GroupedList {
                GroupedValueRow("群成员", "${memberCount + 1} 人") { onOpenMembers(id) }
                RowDivider()
                GroupedValueRow("头像与头像框", "") { showLook = true }
            }
            GroupedList {
                FieldRow("我的名字", vm.myName) { vm.myName = it }
                RowDivider()
                FieldBlock("我的设定", vm.myPersona, minLines = 3) { vm.myPersona = it }
            }
            GroupedList {
                FieldRow("记忆条数", vm.maxMemory, KeyboardType.Number) { vm.maxMemory = it }
                RowDivider()
                FieldRow("最少回复条数", vm.replyMin, KeyboardType.Number) { vm.replyMin = it }
                RowDivider()
                FieldRow("最多回复条数", vm.replyMax, KeyboardType.Number) { vm.replyMax = it }
                RowDivider()
                GroupedValueRow("专属表情", "") { onOpenStickers(id) }
            }
            ChatLookSection(id)
            ChatHistorySection(id, vm.name)
            GroupedList {
                GroupedActionRow("删除群聊", destructive = true) { confirmDelete = true }
            }
        }
    }

    if (showLook) {
        AvatarLookDialog(id) { showLook = false }
    }

    if (confirmDelete) {
        AppleDialog(
            title = "删除这个群聊？",
            message = "聊天记录会一起删除，成员角色不受影响",
            onDismiss = { confirmDelete = false },
            actions = listOf(
                AppleAction("取消") { confirmDelete = false },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    confirmDelete = false
                    vm.delete(onDeleted)
                }
            )
        )
    }
}
