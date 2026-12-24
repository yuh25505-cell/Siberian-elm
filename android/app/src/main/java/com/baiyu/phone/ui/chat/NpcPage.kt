package com.baiyu.phone.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.common.newId
import com.baiyu.phone.domain.Npc
import com.baiyu.phone.domain.NpcCodec
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.ScreenTopBar
import kotlinx.coroutines.launch

/** 当前聊天角色的 NPC 库：点一下编辑，长按删除。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NpcPage(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val cid = AppState.openChatId ?: return
    val flow = remember(cid) { app.db.characterDao().observe(cid) }
    val character by flow.collectAsState(initial = null)
    val npcs = NpcCodec.decode(character?.groupMeta.orEmpty())
    var editing by remember { mutableStateOf<Npc?>(null) }
    var deleting by remember { mutableStateOf<Npc?>(null) }

    fun change(edit: (List<Npc>) -> List<Npc>) {
        scope.launch {
            val c = app.db.characterDao().get(cid) ?: return@launch
            val list = edit(NpcCodec.decode(c.groupMeta))
            app.db.characterDao().save(c.copy(groupMeta = NpcCodec.encode(c.groupMeta, list)))
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = colors.background) {
            Column(Modifier.fillMaxSize()) {
                ScreenTopBar(
                    title = "NPC",
                    leading = { TextButton(onClick = onClose) { Text("完成", fontSize = 17.sp) } },
                    trailing = { TextButton(onClick = { editing = Npc("", "", "") }) { Text("＋", fontSize = 24.sp) } }
                )
                if (character != null && npcs.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("暂无 NPC", color = colors.onSurfaceVariant, fontSize = 17.sp)
                    }
                }
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
                    npcs.forEach { n ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.surface)
                                .combinedClickable(onClick = { editing = n }, onLongClick = { deleting = n })
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(n.avatar, n.name, 46.dp)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(n.name, color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                                if (n.persona.isNotBlank()) {
                                    Text(n.persona, color = colors.onSurfaceVariant, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { n ->
        NpcEditor(n, onCancel = { editing = null }) { saved ->
            change { list ->
                if (saved.id.isEmpty()) list + saved.copy(id = newId())
                else list.map { if (it.id == saved.id) saved else it }
            }
            editing = null
        }
    }

    deleting?.let { n ->
        AppleDialog(
            title = "删除“${n.name}”？",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("删除") {
                    change { list -> list.filterNot { it.id == n.id } }
                    deleting = null
                },
                AppleAction("取消", AppleAction.Style.Bold) { deleting = null }
            )
        )
    }
}

@Composable
private fun NpcEditor(npc: Npc, onCancel: () -> Unit, onSave: (Npc) -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val colors = MaterialTheme.colorScheme
    var name by remember { mutableStateOf(npc.name) }
    var persona by remember { mutableStateOf(npc.persona) }
    var avatar by remember { mutableStateOf(npc.avatar) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { app.avatars.saveFromUri(it) }?.let { avatar = it }
    }

    @Composable
    fun field(value: String, hint: String, lines: Int, onChange: (String) -> Unit) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.background)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (value.isEmpty()) Text(hint, color = colors.onSurfaceVariant, fontSize = 16.sp)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = lines == 1,
                minLines = lines,
                maxLines = if (lines == 1) 1 else 8,
                textStyle = TextStyle(color = colors.onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    Dialog(onDismissRequest = onCancel) {
        Surface(shape = RoundedCornerShape(14.dp), color = colors.surface) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    if (npc.id.isEmpty()) "新 NPC" else "编辑 NPC",
                    color = colors.onSurface,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 18.dp, bottom = 10.dp)
                )
                Avatar(
                    avatar, name.ifBlank { "＋" }, 72.dp,
                    Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp)
                        .clickable { picker.launch("image/*") }
                )
                field(name, "名字", 1) { name = it }
                field(persona, "设定", 4) { persona = it }
                HorizontalDivider(Modifier.padding(top = 12.dp))
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Box(Modifier.weight(1f).clickable(onClick = onCancel).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text("取消", color = colors.primary, fontSize = 17.sp)
                    }
                    VerticalDivider()
                    Box(
                        Modifier.weight(1f)
                            .clickable(enabled = name.isNotBlank()) { onSave(Npc(npc.id, name.trim(), persona.trim(), avatar)) }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "保存",
                            color = colors.primary.copy(alpha = if (name.isNotBlank()) 1f else 0.4f),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
