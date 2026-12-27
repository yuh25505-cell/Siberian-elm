package com.baiyu.phone.ui.characters

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.data.settings.Nai
import com.baiyu.phone.data.settings.Relation
import com.baiyu.phone.data.settings.RelationStore
import com.baiyu.phone.domain.ChatExtras
import com.baiyu.phone.domain.RelationFlow
import com.baiyu.phone.ui.chat.ChatJump
import com.baiyu.phone.ui.chat.ChatLookInline
import com.baiyu.phone.ui.chat.ChatSearchDialog
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.FieldBlock
import com.baiyu.phone.ui.components.FieldRow
import com.baiyu.phone.ui.components.GroupedSwitchRow
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.MoeButton
import com.baiyu.phone.ui.components.MoeCard
import com.baiyu.phone.ui.components.MoeChip
import com.baiyu.phone.ui.components.MoeInput
import com.baiyu.phone.ui.components.isDarkLook
import com.baiyu.phone.ui.look.AvatarLookDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 私聊的聊天设置页，分组和顺序照网页版。 */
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
    val scope = rememberCoroutineScope()

    var pickingBooks by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showLook by remember { mutableStateOf(false) }
    var showLibrary by remember { mutableStateOf(false) }
    var showCouple by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var chatBefore by remember { mutableStateOf<String?>(null) }
    val relations by RelationStore.get(app).value.collectAsStateWithLifecycle()
    val looks by LookStore.get(app).value.collectAsStateWithLifecycle()
    val naiOn = remember { Nai.load(app).enabled }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.pickAvatar(uri)
    }
    val myAvatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val path = withContext(Dispatchers.IO) { app.avatars.saveFromUri(uri) } ?: return@launch
            LookStore.get(app).pick(LookStore.myAvatar(id), path)
            vm.pendingMyAvatar = ""
        }
    }
    val linkedCount = books.count { it.id in vm.linkedIds }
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
                if (vm.isNew) "✨ 新角色 ✨" else "✨ 聊天设置 ✨",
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
                    MoeInput("角色真名", vm.name) { vm.name = it }
                    if (!vm.isNew) RemarkGroupSection(id)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(15.dp)
                    ) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("对方头像", fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
                            Avatar(
                                path = vm.avatarPath,
                                name = vm.name,
                                size = 72.dp,
                                modifier = Modifier.clickable { avatarPicker.launch("image/*") }
                            )
                            Spacer(Modifier.height(6.dp))
                            MoeButton("上传") { avatarPicker.launch("image/*") }
                            if (!vm.isNew) {
                                MoeButton("相框") { showLook = true }
                                MoeButton("图库") { showLibrary = true }
                            }
                        }
                        if (!vm.isNew) {
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("我的头像", fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
                                Avatar(
                                    path = vm.pendingMyAvatar.ifBlank {
                                        looks.picks[LookStore.myAvatar(id)].orEmpty()
                                    },
                                    name = vm.myName.ifBlank { "我" },
                                    size = 72.dp,
                                    modifier = Modifier.clickable { myAvatarPicker.launch("image/*") }
                                )
                                Spacer(Modifier.height(6.dp))
                                MoeButton("上传") { myAvatarPicker.launch("image/*") }
                                MoeButton("相框") { showLook = true }
                            }
                        }
                    }
                    PersonaLibrarySection(vm)
                    if (!vm.isNew) MoeButton("❤️ 情侣头像模式") { showCouple = true }
                }

                MoeCard("🧠 AI大脑与设定") {
                    FieldBlock("对方人设", vm.aiPersona, minLines = 6) { vm.aiPersona = it }
                    FieldRow("我的名字", vm.myName) { vm.myName = it }
                    FieldBlock("我的人设", vm.myPersona, minLines = 3) { vm.myPersona = it }
                    if (!vm.isNew) MoeButton("😶 表情包") { onOpenStickers(id) }
                    if (!vm.isNew) WeiboRoleFields(id)
                    GroupedValueRow("关联世界书", if (linkedCount == 0) "-- 点击选择 --" else "已选 ${linkedCount} 本") {
                        pickingBooks = true
                    }
                    if (!vm.isNew) ChatContextSection(id, time = false, nai = false, usage = false)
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
                    if (!vm.isNew) ChatContextSection(id, link = false, time = false, nai = false)
                }

                MoeCard("🎮 玩法与模式") {
                    GroupedSwitchRow("线下模式", vm.offlineEnabled) { vm.offlineEnabled = it }
                    if (vm.offlineEnabled) {
                        OfflinePresetRow(vm.offlinePrompt, vm.offlineStyle) { p, s ->
                            vm.offlinePrompt = p
                            vm.offlineStyle = s
                        }
                        FieldBlock("场景提示词", vm.offlinePrompt, minLines = 3) { vm.offlinePrompt = it }
                        FieldBlock("文风要求", vm.offlineStyle, minLines = 3) { vm.offlineStyle = it }
                        FieldRow("期望字数", vm.offlineWords, KeyboardType.Number) { vm.offlineWords = it }
                        if (!vm.isNew && naiOn) {
                            val key = ChatExtras.offlineDrawKey(id)
                            GroupedSwitchRow("每轮自动生图", looks.picks[key] == "1") {
                                LookStore.get(app).pick(key, if (it) "1" else "")
                            }
                        }
                    }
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
                        if (!vm.isNew) {
                            MoeButton("查看/管理总结") { onOpenSummaries(id) }
                            ManualSummaryButton(id)
                        }
                    }
                    if (!vm.isNew) {
                        SparkRow(id)
                        ChatContextSection(id, link = false, nai = false, usage = false)
                    }
                }

                MoeCard("📞 语音与视频") {
                    if (!vm.isNew) VoiceCardSection(id)
                    CallSettingsSection(vm, id)
                }

                if (!vm.isNew) {
                    MoeCard("🎨 视觉美化") {
                        ChatLookInline(id)
                        ChatContextSection(id, link = false, time = false, usage = false)
                    }
                    MoeCard("💾 数据与操作") {
                        ChatHistorySection(id, vm.name, extras = false)
                        MoeButton("🔍 查找聊天内容") {
                            chatBefore = AppState.openChatId
                            AppState.openChatId = id
                            searching = true
                        }
                        if (relations.of(id).status == Relation.FRIEND) {
                            MoeButton("🚫 拉黑对方", danger = true) { confirmBlock = true }
                        }
                        MoeButton("删除角色", danger = true) { confirmDelete = true }
                    }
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

/** 网页版右下、左下的两个圆形浮动按钮。 */
@Composable
private fun Fab(
    icon: String,
    label: String,
    brush: Brush,
    color: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier
            .size(60.dp)
            .shadow(6.dp, CircleShape)
            .background(brush, CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(icon, fontSize = 18.sp)
        Text(label, fontSize = 10.sp, color = color)
    }
}
