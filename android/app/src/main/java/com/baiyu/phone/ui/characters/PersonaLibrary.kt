package com.baiyu.phone.ui.characters

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.data.settings.Persona
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 我的人设库：点一条套用到“我的设定”和我的头像，长按编辑或删除。 */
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
        Dialog(onDismissRequest = { open = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column {
                    ScreenTopBar(
                        title = "我的人设库",
                        leading = { TextButton(onClick = { open = false }) { Text("完成", fontSize = 17.sp) } },
                        trailing = { TextButton(onClick = { editing = -1 }) { Text("添加", fontSize = 17.sp) } }
                    )
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        if (list.isNotEmpty()) {
                            GroupedList {
                                list.forEachIndexed { i, persona ->
                                    if (i > 0) RowDivider()
                                    Row(
                                        modifier = Modifier.fillMaxWidth()
                                            .combinedClickable(
                                                onClick = {
                                                    vm.myPersona = persona.text
                                                    if (persona.avatar.isNotBlank()) vm.pendingMyAvatar = persona.avatar
                                                    open = false
                                                },
                                                onLongClick = { picked = i }
                                            )
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PersonaAvatar(persona.avatar, 48.dp)
                                        Text(
                                            persona.text,
                                            fontSize = 16.sp,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(start = 12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    picked?.let { i ->
        AppleDialog(
            title = "人设",
            onDismiss = { picked = null },
            actions = listOf(
                AppleAction("编辑") { editing = i; picked = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.setPersonas(list.filterIndexed { n, _ -> n != i })
                    picked = null
                },
                AppleAction("取消", AppleAction.Style.Bold) { picked = null }
            )
        )
    }

    editing?.let { i ->
        PersonaEditor(
            store = store,
            title = if (i < 0) "添加人设" else "编辑人设",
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

    Dialog(onDismissRequest = cancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column {
                ScreenTopBar(
                    title = title,
                    leading = { TextButton(onClick = cancel) { Text("取消", fontSize = 17.sp) } },
                    trailing = {
                        TextButton(
                            enabled = text.isNotBlank() || avatar.isNotBlank(),
                            onClick = { onSave(Persona(text.trim(), avatar)) }
                        ) { Text("保存", fontSize = 17.sp) }
                    }
                )
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.padding(top = 16.dp).clip(CircleShape).clickable { picker.launch("image/*") }) {
                        PersonaAvatar(avatar, 96.dp)
                    }
                    TextButton(onClick = { picker.launch("image/*") }) { Text("选择头像", fontSize = 15.sp) }
                    GroupedList {
                        BasicTextField(
                            value = text,
                            onValueChange = { text = it },
                            textStyle = TextStyle(fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp).padding(16.dp)
                        )
                    }
                }
            }
        }
    }
}
