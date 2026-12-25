package com.baiyu.phone.ui.characters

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
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.data.settings.Nai
import com.baiyu.phone.data.settings.Relation
import com.baiyu.phone.data.settings.RelationStore
import com.baiyu.phone.domain.ChatExtras
import com.baiyu.phone.domain.RelationFlow
import com.baiyu.phone.ui.chat.ChatLookSection
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.FieldBlock
import com.baiyu.phone.ui.components.FieldRow
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedSwitchRow
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar
import com.baiyu.phone.ui.look.AvatarLookDialog

@Composable
fun CharacterEditScreen(
    id: String,
    onClose: () -> Unit,
    onDeleted: () -> Unit,
    onOpenSummaries: (String) -> Unit,
    onOpenStickers: (String) -> Unit
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: CharacterEditViewModel = viewModel(key = "char-edit-$id") { CharacterEditViewModel(app, id) }
    val books by vm.books.collectAsStateWithLifecycle()

    var pickingBooks by remember { mutableStateOf(false) }
    var pickingMode by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showLook by remember { mutableStateOf(false) }
    var showLibrary by remember { mutableStateOf(false) }
    var showCouple by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    val relations by RelationStore.get(app).value.collectAsStateWithLifecycle()
    val looks by LookStore.get(app).value.collectAsStateWithLifecycle()
    val naiOn = remember { Nai.load(app).enabled }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.pickAvatar(uri)
    }
    val linkedCount = books.count { it.id in vm.linkedIds }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        ScreenTopBar(
            title = if (vm.isNew) "新角色" else "角色设定",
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
                FieldRow("名字", vm.name) { vm.name = it }
            }
            if (!vm.isNew) RemarkGroupSection(id)
            GroupedList {
                FieldBlock("角色设定", vm.aiPersona, minLines = 6) { vm.aiPersona = it }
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
                GroupedValueRow("世界书", if (linkedCount == 0) "无" else "${linkedCount} 本") {
                    pickingBooks = true
                }
            }
            GroupedList {
                GroupedSwitchRow("线下模式", vm.offlineEnabled) { vm.offlineEnabled = it }
                if (vm.offlineEnabled) {
                    RowDivider()
                    OfflinePresetRow(vm.offlinePrompt, vm.offlineStyle) { p, s ->
                        vm.offlinePrompt = p
                        vm.offlineStyle = s
                    }
                    RowDivider()
                    FieldBlock("场景提示", vm.offlinePrompt, minLines = 3) { vm.offlinePrompt = it }
                    RowDivider()
                    FieldBlock("文风要求", vm.offlineStyle, minLines = 3) { vm.offlineStyle = it }
                    RowDivider()
                    FieldRow("回复字数", vm.offlineWords, KeyboardType.Number) { vm.offlineWords = it }
                    if (!vm.isNew && naiOn) {
                        RowDivider()
                        val key = ChatExtras.offlineDrawKey(id)
                        GroupedSwitchRow("每轮自动生图", looks.picks[key] == "1") {
                            LookStore.get(app).pick(key, if (it) "1" else "")
                        }
                    }
                }
            }
            GroupedList {
                GroupedSwitchRow("记忆总结", vm.summaryEnabled) { vm.summaryEnabled = it }
                if (vm.summaryEnabled) {
                    RowDivider()
                    GroupedValueRow("总结方式", if (vm.summaryAuto) "自动" else "手动") {
                        pickingMode = true
                    }
                    RowDivider()
                    FieldRow("每隔几条", vm.summaryCount, KeyboardType.Number) { vm.summaryCount = it }
                    RowDivider()
                    FieldBlock("总结提示词", vm.summaryPrompt, minLines = 3) { vm.summaryPrompt = it }
                }
                if (!vm.isNew) {
                    RowDivider()
                    GroupedValueRow("对话记忆", "") { onOpenSummaries(id) }
                }
            }
            CallSettingsSection(vm)
            if (!vm.isNew) {
                GroupedList {
                    GroupedValueRow("头像与头像框", "") { showLook = true }
                    RowDivider()
                    GroupedValueRow("头像库", "") { showLibrary = true }
                    RowDivider()
                    GroupedValueRow("情侣头像", "") { showCouple = true }
                    RowDivider()
                    GroupedValueRow("专属表情", "") { onOpenStickers(id) }
                }
                ChatLookSection(id)
                ChatHistorySection(id, vm.name)
                GroupedList {
                    if (relations.of(id).status == Relation.FRIEND) {
                        GroupedActionRow("拉黑", destructive = true) { confirmBlock = true }
                        RowDivider()
                    }
                    GroupedActionRow("删除角色", destructive = true) { confirmDelete = true }
                }
            }
        }
    }

    if (showLook) {
        AvatarLookDialog(id) { showLook = false }
    }

    if (showLibrary) {
        AvatarLibraryDialog(id) { showLibrary = false }
    }

    if (showCouple) {
        CoupleAvatarDialog(id) {
            showCouple = false
            vm.refreshAvatar()
        }
    }

    if (pickingBooks) {
        AppleChoiceDialog(
            title = "绑定世界书",
            options = books.map { it.id to it.name },
            selected = vm.linkedIds,
            multi = true,
            emptyText = "还没有世界书",
            onConfirm = { vm.linkedIds = it; pickingBooks = false },
            onDismiss = { pickingBooks = false }
        )
    }

    if (pickingMode) {
        AppleChoiceDialog(
            title = "总结方式",
            options = listOf("auto" to "自动", "manual" to "手动"),
            selected = setOf(if (vm.summaryAuto) "auto" else "manual"),
            multi = false,
            emptyText = "",
            onConfirm = { picked ->
                picked.firstOrNull()?.let { vm.summaryAuto = it == "auto" }
                pickingMode = false
            },
            onDismiss = { pickingMode = false }
        )
    }

    if (confirmBlock) {
        AppleDialog(
            title = "确认拉黑",
            message = "确定要拉黑“${vm.name}”吗？拉黑后无法发消息，直到解除拉黑或通过对方的好友申请。",
            onDismiss = { confirmBlock = false },
            actions = listOf(
                AppleAction("取消") { confirmBlock = false },
                AppleAction("拉黑", AppleAction.Style.Destructive) {
                    confirmBlock = false
                    RelationFlow.block(app, id)
                    onClose()
                }
            )
        )
    }

    if (confirmDelete) {
        AppleDialog(
            title = "删除这个角色？",
            message = "聊天记录会一起删除",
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
