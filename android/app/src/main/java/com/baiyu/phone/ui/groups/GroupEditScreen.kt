package com.baiyu.phone.ui.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.baiyu.phone.common.AppState
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.characters.ChatContextSection
import com.baiyu.phone.ui.characters.Fab
import com.baiyu.phone.ui.characters.ManualSummaryButton
import com.baiyu.phone.ui.chat.ChatJump
import com.baiyu.phone.ui.chat.ChatLookInline
import com.baiyu.phone.ui.chat.ChatSearchDialog
import com.baiyu.phone.ui.components.MoeButton
import com.baiyu.phone.ui.components.MoeCard
import com.baiyu.phone.ui.components.MoeChip
import com.baiyu.phone.ui.components.MoeInput
import com.baiyu.phone.ui.components.isDarkLook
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
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.FieldBlock
import com.baiyu.phone.ui.components.FieldRow
import com.baiyu.phone.ui.components.GroupedSwitchRow
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.look.AvatarLookDialog

/**
 * 群聊设置页，样子和网页版的“聊天设置”一样：分组卡片，左下取消、右下保存。
 * 群成员、头像框、表情包、总结这些入口和原来一样；删群会连聊天记录一起删，成员角色本身不受影响。
 */
@Composable
fun GroupEditScreen(
    id: String,
    onClose: () -> Unit,
    onDeleted: () -> Unit,
    onOpenStickers: (String) -> Unit,
    onOpenMembers: (String) -> Unit,
    onOpenSummaries: (String) -> Unit
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val vm: GroupEditViewModel = viewModel(key = "group-edit-$id") { GroupEditViewModel(app, id) }
    val memberCount by vm.memberCount.collectAsStateWithLifecycle()
    val books by vm.books.collectAsStateWithLifecycle()
    val looks by LookStore.get(app).value.collectAsStateWithLifecycle()

    var confirmDelete by remember { mutableStateOf(false) }
    var showLook by remember { mutableStateOf(false) }
    var pickingBooks by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var chatBefore by remember { mutableStateOf<String?>(null) }
    val linkedCount = books.count { it.id in vm.linkedIds }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.pickAvatar(uri)
    }
    val dark = isDarkLook()

    Column(
        Modifier
            .fillMaxSize()
            .background(if (dark) Color(0xFF1A1A1A) else Color(0xFFF4F7F9))
            .imePadding()
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(if (dark) Color(0xFF1E1E1E) else Color.White)
                .statusBarsPadding()
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "✨ 聊天设置 ✨",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                MoeCard("📝 基础资料") {
                    MoeInput("群聊名称", vm.name) { vm.name = it }
                    MoeInput("我的群昵称", vm.myName) { vm.myName = it }
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(15.dp)
                    ) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("群头像", fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
                            Avatar(
                                path = vm.avatarPath,
                                name = vm.name,
                                size = 72.dp,
                                modifier = Modifier.clickable { avatarPicker.launch("image/*") }
                            )
                            Spacer(Modifier.height(6.dp))
                            MoeButton("上传") { avatarPicker.launch("image/*") }
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("我的头像", fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
                            Avatar(
                                path = looks.picks[LookStore.myAvatar(id)].orEmpty(),
                                name = vm.myName.ifBlank { "我" },
                                size = 72.dp,
                                modifier = Modifier.clickable { showLook = true }
                            )
                            Spacer(Modifier.height(6.dp))
                            MoeButton("头像与头像框") { showLook = true }
                        }
                    }
                }

                MoeCard("🧠 AI大脑与设定") {
                    FieldBlock("我的人设", vm.myPersona, minLines = 3) { vm.myPersona = it }
                    MoeButton("👥 管理群成员（${memberCount + 1} 人）") { onOpenMembers(id) }
                    MoeButton("😶 表情包") { onOpenStickers(id) }
                    GroupedValueRow("关联世界书", if (linkedCount == 0) "-- 点击选择 --" else "已选 ${linkedCount} 本") {
                        pickingBooks = true
                    }
                    ChatContextSection(id, time = false, nai = false, usage = false)
                    FieldRow("上下文记忆条数", vm.maxMemory, KeyboardType.Number) { vm.maxMemory = it }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MoeInput("最少回复条数", vm.replyMin, Modifier.weight(1f), KeyboardType.Number) { vm.replyMin = it }
                        Text("至", fontSize = 14.sp, modifier = Modifier.padding(bottom = 16.dp))
                        MoeInput("最多回复条数", vm.replyMax, Modifier.weight(1f), KeyboardType.Number) { vm.replyMax = it }
                    }
                    ChatContextSection(id, link = false, time = false, nai = false)
                }

                MoeCard("🎮 玩法与模式") {
                    GroupedSwitchRow("长期记忆总结", vm.summaryEnabled) { vm.summaryEnabled = it }
                    if (vm.summaryEnabled) {
                        Row(
                            Modifier.padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MoeChip("自动总结", vm.summaryAuto) { vm.summaryAuto = true }
                            MoeChip("手动总结", !vm.summaryAuto) { vm.summaryAuto = false }
                        }
                        FieldRow("触发条数", vm.summaryCount, KeyboardType.Number) { vm.summaryCount = it }
                        FieldBlock("总结提示词", vm.summaryPrompt, minLines = 3) { vm.summaryPrompt = it }
                    }
                    MoeButton("查看/管理总结") { onOpenSummaries(id) }
                    if (vm.summaryEnabled) ManualSummaryButton(id)
                    ChatContextSection(id, link = false, nai = false, usage = false)
                }

                MoeCard("🎨 视觉美化") {
                    ChatLookInline(id)
                    ChatContextSection(id, link = false, time = false, usage = false)
                }

                MoeCard("💾 数据与操作") {
                    ChatHistorySection(id, vm.name)
                    MoeButton("🔍 查找聊天内容") {
                        chatBefore = AppState.openChatId
                        AppState.openChatId = id
                        searching = true
                    }
                    MoeButton("删除群聊", danger = true) { confirmDelete = true }
                }
                Spacer(Modifier.height(80.dp))
            }
            Fab(
                icon = "❌",
                label = "取消",
                brush = Brush.linearGradient(
                    if (dark) listOf(Color(0xFF333333), Color(0xFF333333)) else listOf(Color.White, Color.White)
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.BottomStart).padding(25.dp),
                onClick = onClose
            )
            Fab(
                icon = "💾",
                label = "保存",
                brush = Brush.linearGradient(listOf(Color(0xFFA1C4FD), Color(0xFFC2E9FB))),
                color = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(25.dp),
                onClick = { vm.save(onClose) }
            )
        }
    }

    if (searching) {
        ChatSearchDialog {
            searching = false
            AppState.openChatId = chatBefore
            if (ChatJump.target.value != null) onClose()
        }
    }

    if (showLook) {
        AvatarLookDialog(id) { showLook = false }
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
