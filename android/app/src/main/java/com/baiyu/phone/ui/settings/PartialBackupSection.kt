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

/** 设置页的“按项目导出 / 按项目导入”。导入只覆盖勾中的项目。 */
@Composable
fun PartialBackupSection() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    var exporting by rememberSaveable { mutableStateOf(false) }
    var source by rememberSaveable { mutableStateOf<Uri?>(null) }
    var available by remember { mutableStateOf<List<String>>(emptyList()) }
    var chosen by rememberSaveable { mutableStateOf(listOf<String>()) }
    var confirm by remember { mutableStateOf(false) }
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
        if (uri != null) run("导出完成") { exportParts(app, chosen.toSet(), uri) }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) run(null) {
            available = partsIn(app, uri)
            chosen = emptyList()
            source = uri
        }
    }

    GroupedList {
        GroupedRow("按项目导出") { chosen = emptyList(); exporting = true }
        RowDivider()
        GroupedRow("按项目导入") { importLauncher.launch(arrayOf("*/*")) }
    }

    RoleBackupSection()

    val importing = source != null && available.isNotEmpty()
    if (exporting || importing) {
        val close = { exporting = false; source = null }
        Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column {
                    ScreenTopBar(
                        title = if (exporting) "按项目导出" else "按项目导入",
                        leading = { TextButton(onClick = close) { Text("取消", fontSize = 17.sp) } },
                        trailing = {
                            TextButton(
                                enabled = chosen.isNotEmpty(),
                                onClick = {
                                    if (exporting) {
                                        exporting = false
                                        exportLauncher.launch("白榆部分备份-${LocalDate.now()}.zip")
                                    } else {
                                        confirm = true
                                    }
                                }
                            ) { Text(if (exporting) "导出" else "导入", fontSize = 17.sp) }
                        }
                    )
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        val parts = BACKUP_PARTS.filter { exporting || it.id in available }
                        GroupedList {
                            parts.forEachIndexed { i, p ->
                                if (i > 0) RowDivider()
                                GroupedRow(p.name, p.id in chosen) {
                                    chosen = if (p.id in chosen) chosen - p.id else chosen + p.id
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirm) {
        AppleDialog(
            title = "勾中的项目会被整个覆盖，确定吗？",
            onDismiss = { confirm = false },
            actions = listOf(
                AppleAction("取消") { confirm = false },
                AppleAction("覆盖", AppleAction.Style.Destructive) {
                    confirm = false
                    val uri = source
                    val ids = chosen.toSet()
                    source = null
                    // 合好之后交给平常的导入，进度和结果弹窗由它显示
                    if (uri != null) run(null) { app.backup.import(mergeParts(app, ids, uri)) }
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
