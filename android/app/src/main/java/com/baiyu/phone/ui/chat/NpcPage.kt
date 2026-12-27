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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.baiyu.phone.ui.components.WebAlert
import com.baiyu.phone.ui.components.WebField
import com.baiyu.phone.ui.components.WebLabel
import com.baiyu.phone.ui.components.WebModal
import com.baiyu.phone.ui.components.WebModalButton
import com.baiyu.phone.ui.components.WebPageHeader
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
        Surface(Modifier.fillMaxSize(), color = colors.surface) {
            Column(Modifier.fillMaxSize()) {
                WebPageHeader("NPC 库管理", onClose) {
                    Text(
                        "+",
                        fontSize = 26.sp,
                        color = colors.primary,
                        modifier = Modifier.clickable { editing = Npc("", "", "") }.padding(horizontal = 6.dp)
                    )
                }
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
                    if (character != null && npcs.isEmpty()) {
                        Text(
                            "这里空空如也，点击右上角“+”添加第一个NPC吧！",
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 50.dp)
                        )
                    }
                    npcs.forEach { n ->
                        Row(
                            Modifier.fillMaxWidth()
                                .combinedClickable(onClick = { editing = n }, onLongClick = { deleting = n })
                                .padding(horizontal = 15.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(n.avatar, n.name, 45.dp)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(n.name, color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    n.persona.take(30) + "...",
                                    color = colors.onSurfaceVariant,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        HorizontalDivider(color = colors.outlineVariant)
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
            title = "删除NPC",
            message = "确定要从“${character?.name.orEmpty()}”的NPC库中删除 “${n.name}” 吗？",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    change { list -> list.filterNot { it.id == n.id } }
                    deleting = null
                }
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
    var nameless by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { app.avatars.saveFromUri(it) }?.let { avatar = it }
    }

    WebModal(
        title = if (npc.id.isEmpty()) "添加新NPC" else "编辑NPC: ${npc.name}",
        onDismiss = onCancel,
        dismissOnOutside = false,
        footer = {
            WebModalButton("取消", false, Modifier.weight(1f), onCancel)
            WebModalButton("保存", true, Modifier.weight(1f)) {
                if (name.isBlank()) nameless = true
                else onSave(Npc(npc.id, name.trim(), persona.trim(), avatar))
            }
        }
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(15.dp)) {
            WebLabel("NPC 名字")
            WebField(name, { name = it }, "")
            WebLabel("头像", Modifier.padding(top = 20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(avatar, name.ifBlank { "?" }, 60.dp)
                Text(
                    "上传头像",
                    fontSize = 14.sp,
                    modifier = Modifier.padding(start = 15.dp).clip(RoundedCornerShape(5.dp))
                        .background(colors.surfaceVariant)
                        .clickable { picker.launch("image/*") }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            WebLabel("人设", Modifier.padding(top = 20.dp))
            WebField(persona, { persona = it }, "在此输入这个人设的详细设定...", lines = 4)
        }
    }

    if (nameless) {
        WebAlert("NPC名字不能为空！") { nameless = false }
    }
}
