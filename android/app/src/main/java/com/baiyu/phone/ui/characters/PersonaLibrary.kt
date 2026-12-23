package com.baiyu.phone.ui.characters

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar

/** 我的人设库：点一条套用到“我的设定”，长按编辑或删除。 */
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
        GroupedValueRow("我的人设库", "") { open = true }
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
                                list.forEachIndexed { i, text ->
                                    if (i > 0) RowDivider()
                                    Text(
                                        text,
                                        fontSize = 16.sp,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                            .combinedClickable(
                                                onClick = { vm.myPersona = text; open = false },
                                                onLongClick = { picked = i }
                                            )
                                            .padding(16.dp)
                                    )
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
        AppleInputDialog(
            title = if (i < 0) "添加人设" else "编辑人设",
            initial = list.getOrNull(i).orEmpty(),
            confirmText = "保存",
            multiline = true,
            onConfirm = { v ->
                val text = v.trim()
                if (text.isNotBlank()) {
                    store.setPersonas(
                        if (i < 0) list + text else list.mapIndexed { n, old -> if (n == i) text else old }
                    )
                }
                editing = null
            },
            onDismiss = { editing = null }
        )
    }
}
