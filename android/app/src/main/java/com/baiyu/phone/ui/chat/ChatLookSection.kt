package com.baiyu.phone.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.ChatLook
import com.baiyu.phone.data.settings.ChatLookStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar
import java.io.File
import kotlin.math.roundToInt

/** 设定页里的“聊天外观”一行，单聊和群聊共用。 */
@Composable
internal fun ChatLookSection(cid: String) {
    var open by remember { mutableStateOf(false) }
    GroupedList {
        GroupedValueRow("聊天外观", "") { open = true }
    }
    if (open) {
        Dialog(onDismissRequest = { open = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                ChatLookPage(cid) { open = false }
            }
        }
    }
}

@Composable
private fun ChatLookPage(cid: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { ChatLookStore.get(app) }
    val looks by store.value.collectAsStateWithLifecycle()
    val look = looks.of(cid)
    var size by remember { mutableFloatStateOf(look.fontSize.toFloat()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) app.avatars.saveFromUri(uri)?.let { store.set(cid, store.value.value.of(cid).copy(background = it)) }
    }
    val theme = chatTheme(look.theme)
    val template = remember(look.template) { templateOf(look.template) }
    var editing by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenTopBar(
            title = "聊天外观",
            leading = { TextButton(onClick = onClose) { Text("完成", fontSize = 17.sp) } }
        )
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(template.page?.current() ?: MaterialTheme.colorScheme.surfaceVariant)
        ) {
            val path = looks.backgroundOf(cid)
            if (path.isNotBlank() && template.page == null) {
                AsyncImage(
                    model = File(path),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val other = template.other.bubble
                val mine = template.mine.bubble
                Sample(
                    "在干嘛呀？", size.roundToInt(),
                    other.fill?.current() ?: theme?.other ?: MaterialTheme.colorScheme.surface,
                    other.text?.current() ?: theme?.otherText ?: MaterialTheme.colorScheme.onSurface,
                    other.radius ?: 18,
                    Alignment.CenterStart
                )
                Sample(
                    "想你了", size.roundToInt(),
                    mine.fill?.current() ?: theme?.mine ?: MaterialTheme.colorScheme.primary,
                    mine.text?.current() ?: theme?.mineText ?: Color.White,
                    mine.radius ?: 18,
                    Alignment.CenterEnd
                )
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            GroupedList {
                GroupedValueRow("聊天背景", if (look.background.isBlank()) "默认" else "已设置") {
                    picker.launch("image/*")
                }
                if (look.background.isNotBlank()) {
                    RowDivider()
                    GroupedActionRow("移除背景", destructive = true) { store.set(cid, look.copy(background = "")) }
                }
            }
            GroupedList {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("字体大小", fontSize = 17.sp)
                        Text("${size.roundToInt()}", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Slider(
                        value = size,
                        onValueChange = { size = it },
                        onValueChangeFinished = { store.set(cid, look.copy(fontSize = size.roundToInt())) },
                        valueRange = ChatLook.MIN_SIZE.toFloat()..ChatLook.MAX_SIZE.toFloat(),
                        steps = ChatLook.MAX_SIZE - ChatLook.MIN_SIZE - 1
                    )
                }
            }
            GroupedList {
                GroupedValueRow("页面模板", if (look.template.isBlank()) "默认" else "自定义") { editing = true }
                if (look.template.isNotBlank()) {
                    RowDivider()
                    GroupedActionRow("恢复默认模板", destructive = true) { confirmReset = true }
                }
            }
            GroupedList {
                ThemeRow("默认", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surface, theme == null) {
                    store.set(cid, look.copy(theme = ""))
                }
                CHAT_THEMES.forEach { t ->
                    RowDivider()
                    ThemeRow(t.name, t.mine, t.other, theme?.id == t.id) { store.set(cid, look.copy(theme = t.id)) }
                }
            }
        }
    }

    if (editing) {
        TemplateEditor(
            saved = look.template,
            onSave = { store.set(cid, store.value.value.of(cid).copy(template = it)) },
            onClose = { editing = false }
        )
    }
    if (confirmReset) {
        AppleDialog(
            title = "恢复默认模板？",
            message = "当前写的模板会被清掉",
            onDismiss = { confirmReset = false },
            actions = listOf(
                AppleAction("取消") { confirmReset = false },
                AppleAction("恢复", AppleAction.Style.Destructive) {
                    confirmReset = false
                    store.set(cid, store.value.value.of(cid).copy(template = ""))
                }
            )
        )
    }
}

@Composable
private fun Sample(text: String, size: Int, background: Color, color: Color, radius: Int, align: Alignment) {
    Box(Modifier.fillMaxWidth(), contentAlignment = align) {
        Text(
            text = text,
            color = color,
            fontSize = size.sp,
            modifier = Modifier.clip(RoundedCornerShape(radius.dp)).background(background)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun ThemeRow(name: String, mine: Color, other: Color, checked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant).padding(1.dp).clip(CircleShape).background(other))
        Spacer(Modifier.size(6.dp))
        Box(Modifier.size(22.dp).clip(CircleShape).background(mine))
        Spacer(Modifier.size(12.dp))
        Text(name, fontSize = 17.sp, modifier = Modifier.weight(1f))
        if (checked) Text("✓", fontSize = 17.sp, color = MaterialTheme.colorScheme.primary)
    }
}
