package com.baiyu.phone.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.ChatLook
import com.baiyu.phone.data.settings.ChatLookStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.MoeButton
import com.baiyu.phone.ui.components.MoeChip
import java.io.File
import kotlin.math.roundToInt

/** 聊天设置“视觉美化”卡片里直接改背景、气泡主题、字号，和网页版一样不用再进一层。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChatLookInline(cid: String) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { ChatLookStore.get(app) }
    val looks by store.value.collectAsStateWithLifecycle()
    val look = looks.of(cid)
    var dragging by remember(cid) { mutableStateOf<Float?>(null) }
    val size = dragging ?: look.fontSize.toFloat()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) app.avatars.saveFromUri(uri)?.let { store.set(cid, store.value.value.of(cid).copy(background = it)) }
    }
    val theme = chatTheme(look.theme)
    val template = remember(look.template) { templateOf(look.template) }
    var editing by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    Text("聊天背景", fontSize = 14.sp, modifier = Modifier.padding(vertical = 6.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(width = 100.dp, height = 150.dp)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            ) {
                if (look.background.isNotBlank()) {
                    AsyncImage(
                        model = File(look.background),
                        contentDescription = "聊天背景",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            if (look.background.isNotBlank()) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 5.dp, y = (-5).dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF3B30))
                        .clickable { store.set(cid, look.copy(background = "")) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("×", color = Color.White, fontSize = 14.sp, lineHeight = 14.sp)
                }
            }
        }
        MoeButton("上传") { picker.launch("image/*") }
    }

    Text("气泡主题", fontSize = 14.sp, modifier = Modifier.padding(vertical = 6.dp))
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        MoeChip("默认", theme == null) { store.set(cid, look.copy(theme = "")) }
        CHAT_THEMES.forEach { t ->
            MoeChip(t.name, theme?.id == t.id) { store.set(cid, look.copy(theme = t.id)) }
        }
    }
    MoeButton("恢复默认主题") { store.set(cid, look.copy(theme = "")) }

    Text("字体大小: ${size.roundToInt()}px", fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
    Slider(
        value = size,
        onValueChange = { dragging = it },
        onValueChangeFinished = {
            dragging?.let { store.set(cid, look.copy(fontSize = it.roundToInt())) }
            dragging = null
        },
        valueRange = ChatLook.MIN_SIZE.toFloat()..ChatLook.MAX_SIZE.toFloat(),
        steps = ChatLook.MAX_SIZE - ChatLook.MIN_SIZE - 1
    )

    BubblePresetRow(cid)

    MoeButton("页面模板") { editing = true }
    if (look.template.isNotBlank()) {
        MoeButton("恢复默认模板", danger = true) { confirmReset = true }
    }

    Text("实时预览", fontSize = 14.sp, modifier = Modifier.padding(vertical = 6.dp))
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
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
            Preview(
                "在干嘛呀？", size.roundToInt(),
                other.fill?.current() ?: theme?.other ?: MaterialTheme.colorScheme.surface,
                other.text?.current() ?: theme?.otherText ?: MaterialTheme.colorScheme.onSurface,
                other.radius ?: 18,
                Alignment.CenterStart
            )
            Preview(
                "想你了", size.roundToInt(),
                mine.fill?.current() ?: theme?.mine ?: MaterialTheme.colorScheme.primary,
                mine.text?.current() ?: theme?.mineText ?: Color.White,
                mine.radius ?: 18,
                Alignment.CenterEnd
            )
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
private fun Preview(text: String, size: Int, background: Color, color: Color, radius: Int, align: Alignment) {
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
