package com.baiyu.phone.ui.characters

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.Remark
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.data.space.SpaceStore
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.space.FriendGroupScreen

/** 角色设定里的“备注名”和“好友分组”，改了马上生效。 */
@Composable
internal fun RemarkGroupSection(cid: String) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val looks by LookStore.get(app).value.collectAsStateWithLifecycle()
    val spaceStore = remember { SpaceStore.get(app) }
    val space by spaceStore.value.collectAsStateWithLifecycle()
    val chats by remember { app.characters.all() }.collectAsStateWithLifecycle(emptyList<CharacterEntity>())

    var editing by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var managing by remember { mutableStateOf(false) }

    val remark = looks.picks[Remark.key(cid)].orEmpty()
    val current = space.groups.firstOrNull { cid in it.members }

    GroupedList {
        GroupedValueRow("备注名", remark.ifBlank { "无" }) { editing = true }
        RowDivider()
        GroupedValueRow("好友分组", current?.name ?: "未分组") { picking = true }
        RowDivider()
        GroupedValueRow("管理分组", "") { managing = true }
    }

    if (editing) {
        AppleInputDialog(
            title = "备注名",
            initial = remark,
            confirmText = "保存",
            allowBlank = true,
            onConfirm = {
                LookStore.get(app).pick(Remark.key(cid), it.trim().trimStart('/'))
                editing = false
            },
            onDismiss = { editing = false }
        )
    }
    if (picking) {
        AppleChoiceDialog(
            title = "好友分组",
            options = listOf("" to "未分组") + space.groups.map { it.id to it.name },
            selected = setOf(current?.id.orEmpty()),
            multi = false,
            emptyText = "",
            onConfirm = { picked ->
                val chosen = picked.firstOrNull()
                if (chosen != null) {
                    spaceStore.update { s ->
                        s.copy(groups = s.groups.map { g ->
                            when {
                                g.id != chosen -> g.copy(members = g.members - cid)
                                cid in g.members -> g
                                else -> g.copy(members = g.members + cid)
                            }
                        })
                    }
                }
                picking = false
            },
            onDismiss = { picking = false }
        )
    }
    if (managing) {
        Dialog(onDismissRequest = { managing = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
                FriendGroupScreen(spaceStore, chats) { managing = false }
            }
        }
    }
}
