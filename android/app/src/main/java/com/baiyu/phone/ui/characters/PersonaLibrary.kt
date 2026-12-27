package com.baiyu.phone.ui.characters

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.data.settings.Persona
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.WebModal
import com.baiyu.phone.ui.components.WebModalAction
import com.baiyu.phone.ui.components.WebModalButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 我的人设库：点一个套用到“我的设定”和我的头像，长按编辑或删除。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PersonaLibrarySection(vm: CharacterEditViewModel) {
    val context = LocalContext.current
    val store = remember { LookStore.get(context) }
    val looks by store.value.collectAsStateWithLifecycle()
    val list = looks.personas
    var open by remember { mutableStateOf(false) }
    // -1 是新增，其他是正在改第几条
    var editing by remember { mutableStateOf<Int?>(null) }
    var picked by remember { mutableStateOf<Int?>(null) }
    var deleting by remember { mutableStateOf<Int?>(null) }

    GroupedList {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { open = true }.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("我的人设库", fontSize = 17.sp, modifier = Modifier.weight(1f))
            if (vm.pendingMyAvatar.isNotBlank()) PersonaAvatar(vm.pendingMyAvatar, 32.dp)
            Text(
                "›",
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }

    if (open) {
        WebModal(
            title = "我的人设库",
            onDismiss = { open = false },
            action = { WebModalAction("添加") { editing = -1 } },
            footer = { WebModalButton("关闭", false, Modifier.weight(1f)) { open = false } }
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(25.dp)) {
                if (list.isEmpty()) {
                    Text(
                        "空空如也~ 点击右上角\"添加\"来创建你的第一个人设预设吧！",
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                list.withIndex().chunked(4).forEach { line ->
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 15.dp),
                        horizontalArrangement = Arrangement.spacedBy(15.dp)
                    ) {
                        line.forEach { (i, persona) ->
                            val shape = RoundedCornerShape(12.dp)
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).clip(shape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                                    .combinedClickable(
                                        onClick = {
                                            vm.myPersona = persona.text
                                            if (persona.avatar.isNotBlank()) vm.pendingMyAvatar = persona.avatar
                                            open = false
                                        },
                                        onLongClick = { picked = i }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (persona.avatar.isNotBlank()) {
                                    AsyncImage(
                                        File(persona.avatar), null, Modifier.matchParentSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Text(
                                        persona.text, fontSize = 12.sp, maxLines = 3,
                                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(4.dp)
                                    )
                                }
                            }
                        }
                        repeat(4 - line.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }

    picked?.let { i ->
        AppleDialog(
            title = "人设预设",
            onDismiss = { picked = null },
            actions = listOf(
                AppleAction("编辑预设") { editing = i; picked = null },
                AppleAction("删除预设", AppleAction.Style.Destructive) { deleting = i; picked = null },
                AppleAction("取消", AppleAction.Style.Bold) { picked = null }
            )
        )
    }

    deleting?.let { i ->
        AppleDialog(
            title = "删除预设",
            message = "确定要删除这个人设预设吗？此操作不可恢复。",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.setPersonas(list.filterIndexed { n, _ -> n != i })
                    deleting = null
                }
            )
        )
    }

    editing?.let { i ->
        PersonaEditor(
            store = store,
            title = if (i < 0) "添加人设预设" else "编辑人设预设",
            initial = list.getOrNull(i) ?: Persona(""),
            onSave = { p ->
                store.setPersonas(
                    if (i < 0) list + p else list.mapIndexed { n, old -> if (n == i) p else old }
                )
                editing = null
            },
            onCancel = { editing = null }
        )
    }
}

@Composable
private fun PersonaAvatar(path: String, size: Dp) {
    Box(Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (path.isNotBlank()) {
            AsyncImage(
                model = File(path),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

@Composable
private fun PersonaEditor(
    store: LookStore,
    title: String,
    initial: Persona,
    onSave: (Persona) -> Unit,
    onCancel: () -> Unit
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(initial.text) }
    var avatar by remember { mutableStateOf(initial.avatar) }
    var empty by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val path = withContext(Dispatchers.IO) { app.avatars.saveFromUri(uri) } ?: return@launch
            if (avatar != initial.avatar) store.dropImage(avatar)
            avatar = path
        }
    }
    val cancel = {
        if (avatar != initial.avatar) store.dropImage(avatar)
        onCancel()
    }

    WebModal(
        title = title,
        onDismiss = cancel,
        dismissOnOutside = false,
        footer = {
            WebModalButton("取消", false, Modifier.weight(1f), cancel)
            WebModalButton("保存", true, Modifier.weight(1f)) {
                if (text.isBlank() && avatar.isBlank()) empty = true else onSave(Persona(text.trim(), avatar))
            }
        }
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(15.dp)) {
            val label = MaterialTheme.colorScheme.onSurfaceVariant
            Text("头像", color = label, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PersonaAvatar(avatar, 60.dp)
                Text(
                    "上传头像",
                    fontSize = 14.sp,
                    modifier = Modifier.padding(start = 15.dp).clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { picker.launch("image/*") }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            Text(
                "人设", color = label, fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 15.dp, bottom = 8.dp)
            )
            Box(
                Modifier.fillMaxWidth().heightIn(min = 110.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                    .padding(12.dp)
            ) {
                if (text.isEmpty()) Text("在此输入这个人设的详细设定...", fontSize = 16.sp, color = label)
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    textStyle = TextStyle(fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (empty) {
        AppleDialog(
            title = "提示",
            message = "头像和人设不能都为空哦！",
            onDismiss = { empty = false },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { empty = false })
        )
    }
}
