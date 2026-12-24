package com.baiyu.phone.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 设置页的“导出单个角色 / 导入单个角色”。 */
@Composable
fun RoleBackupSection() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    var roles by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var chosen by rememberSaveable { mutableStateOf("") }
    var incoming by remember { mutableStateOf<Pair<Uri, String>?>(null) }
    var working by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun run(done: String?, block: suspend () -> Unit) {
        working = true
        scope.launch {
            val result = runCatching { block() }
            working = false
            message = result.exceptionOrNull()?.let { it.message ?: "没成功" } ?: done
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) run("导出完成") { exportRole(app, chosen, uri) }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) run(null) { incoming = uri to roleNameIn(app, uri) }
    }

    GroupedList {
        GroupedRow("导出单个角色") {
            scope.launch { roles = app.db.characterDao().list().filter { !it.isGroup }.map { it.id to it.name } }
        }
        RowDivider()
        GroupedRow("导入单个角色") { importLauncher.launch(arrayOf("*/*")) }
    }

    roles?.let { list ->
        Dialog(onDismissRequest = { roles = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column {
                    ScreenTopBar(
                        title = "选择角色",
                        leading = { TextButton(onClick = { roles = null }) { Text("取消", fontSize = 17.sp) } },
                        trailing = {}
                    )
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        GroupedList {
                            list.forEachIndexed { i, (id, name) ->
                                if (i > 0) RowDivider()
                                GroupedRow(name) {
                                    chosen = id
                                    roles = null
                                    exportLauncher.launch("白榆角色-$name-${LocalDate.now()}.zip")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    incoming?.let { (uri, name) ->
        AppleDialog(
            title = "“$name”的设定和聊天记录会被覆盖，确定吗？",
            onDismiss = { incoming = null },
            actions = listOf(
                AppleAction("取消") { incoming = null },
                AppleAction("覆盖", AppleAction.Style.Destructive) {
                    incoming = null
                    run(null) { app.backup.import(mergeRole(app, uri)) }
                }
            )
        )
    }

    if (working) AppleProgressDialog("请稍候")

    message?.let { text ->
        AppleDialog(
            title = text,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }),
            onDismiss = { message = null }
        )
    }
}
