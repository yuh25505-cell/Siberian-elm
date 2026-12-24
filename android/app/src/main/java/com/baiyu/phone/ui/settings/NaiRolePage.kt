package com.baiyu.phone.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.NaiRole
import com.baiyu.phone.ui.components.*

/** 先选角色，再填这个角色自己的生图提示词。 */
@Composable
internal fun NaiRolePage(onClose: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as BaiyuApp
    val flow = remember { app.db.characterDao().all() }
    val characters by flow.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<Pair<String, String>?>(null) }
    var role by remember { mutableStateOf(NaiRole()) }
    val done = {
        val current = editing
        if (current == null) onClose()
        else {
            NaiRole.save(context, current.first, role)
            editing = null
        }
    }

    Dialog(onDismissRequest = done, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.statusBarsPadding().imePadding()) {
                ScreenTopBar(
                    title = editing?.second ?: "角色专属提示词",
                    trailing = { TextButton(onClick = done) { Text("完成", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) } },
                )
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
                    if (editing != null) {
                        GroupedList {
                            GroupedRow("系统提示词", !role.useRole) { role = role.copy(useRole = false) }
                            RowDivider()
                            GroupedRow("角色专属提示词", role.useRole) { role = role.copy(useRole = true) }
                        }
                        if (role.useRole) {
                            GroupedList {
                                FieldBlock("正面提示词", role.positive, minLines = 4) { role = role.copy(positive = it) }
                                RowDivider()
                                FieldBlock("负面提示词", role.negative, minLines = 4) { role = role.copy(negative = it) }
                            }
                        }
                    } else if (characters.isNotEmpty()) {
                        GroupedList {
                            characters.forEachIndexed { index, c ->
                                if (index > 0) RowDivider()
                                GroupedRow(c.name, false) {
                                    role = NaiRole.load(context, c.id)
                                    editing = c.id to c.name
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
