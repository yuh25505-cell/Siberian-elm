package com.baiyu.phone.ui.characters

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.domain.ChatContext
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.FieldRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedSwitchRow
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.groups.GroupActivitySection
import com.baiyu.phone.ui.settings.NaiRoleSection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 设定页里的“记忆互通”“时间感知”和用量统计，单聊和群聊共用，改了马上生效。
 * 单聊设置页按网页版分卡片，用后面几个开关只显示其中一部分。
 */
@Composable
internal fun ChatContextSection(
    cid: String,
    link: Boolean = true,
    time: Boolean = true,
    nai: Boolean = true,
    usage: Boolean = true
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { LookStore.get(app) }
    val looks by store.value.collectAsStateWithLifecycle()
    val chats by remember { app.characters.all() }.collectAsStateWithLifecycle(emptyList<CharacterEntity>())

    var picking by remember { mutableStateOf(false) }
    var editingTime by remember { mutableStateOf(false) }
    var badTime by remember { mutableStateOf(false) }

    val linkage = ChatContext.decode(looks.picks[ChatContext.linkKey(cid)].orEmpty())
    val others = chats.filter { it.id != cid }
    val linked = others.count { it.id in linkage.ids }
    val aware = looks.picks[ChatContext.timeOffKey(cid)] != "1"
    val custom = looks.picks[ChatContext.timeKey(cid)].orEmpty()

    if (link) {
        GroupedList {
            GroupedValueRow("记忆互通", if (linked == 0) "无" else "$linked 个") { picking = true }
            if (linked > 0) {
                RowDivider()
                FieldRow("互通条数", linkage.depth, androidx.compose.ui.text.input.KeyboardType.Number) {
                    store.pick(ChatContext.linkKey(cid), ChatContext.encode(linkage.copy(depth = it)))
                }
            }
        }
    }
    if (time) {
        GroupedList {
            GroupedSwitchRow("时间感知", aware) { store.pick(ChatContext.timeOffKey(cid), if (it) "" else "1") }
            if (!aware) {
                RowDivider()
                GroupedValueRow("自定义时间", custom.ifBlank { "未设置" }) { editingTime = true }
            }
        }
    }
    if (nai) chats.firstOrNull { it.id == cid }?.let { NaiRoleSection(cid, it.name) }
    if (time && chats.any { it.id == cid && it.isGroup }) {
        GroupActivitySection(cid)
    }
    if (usage) UsageRow(cid)

    if (picking) {
        AppleChoiceDialog(
            title = "记忆互通",
            options = others.map { it.id to it.name },
            selected = linkage.ids,
            multi = true,
            emptyText = "没有可以链接的聊天",
            onConfirm = {
                store.pick(ChatContext.linkKey(cid), ChatContext.encode(linkage.copy(ids = it)))
                picking = false
            },
            onDismiss = { picking = false }
        )
    }
    if (editingTime) {
        AppleInputDialog(
            title = "自定义时间",
            initial = custom.ifBlank { SimpleDateFormat(ChatContext.TIME_PATTERN, Locale.CHINA).format(Date()) },
            confirmText = "保存",
            onConfirm = {
                if (ChatContext.parseTime(it) == null) {
                    badTime = true
                } else {
                    store.pick(ChatContext.timeKey(cid), it.trim())
                }
                editingTime = false
            },
            onDismiss = { editingTime = false }
        )
    }
    if (badTime) {
        AppleDialog(
            title = "时间格式不对",
            onDismiss = { badTime = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { badTime = false })
        )
    }
}
