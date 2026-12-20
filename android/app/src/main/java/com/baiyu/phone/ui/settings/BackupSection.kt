package com.baiyu.phone.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.domain.BackupState
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.RowDivider
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private fun backupFileName(): String =
    "白榆备份-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")) + ".zip"

/** 设置页里的“导出备份 / 导入备份”。导入前要选好文件再确认，确认后才会覆盖。 */
@Composable
fun BackupSection() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val state by app.backup.state.collectAsStateWithLifecycle()
    var pending by rememberSaveable { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> if (uri != null) app.backup.export(uri) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) pending = uri }

    GroupedList {
        GroupedRow("导出备份") { exportLauncher.launch(backupFileName()) }
        RowDivider()
        GroupedRow("导入备份") { importLauncher.launch(arrayOf("*/*")) }
    }

    pending?.let { uri ->
        AppleDialog(
            title = "导入会清空现在所有内容，确定覆盖吗？",
            actions = listOf(
                AppleAction("取消") { pending = null },
                AppleAction("覆盖", AppleAction.Style.Destructive) {
                    pending = null
                    app.backup.import(uri)
                }
            ),
            onDismiss = { pending = null }
        )
    }

    when (val s = state) {
        is BackupState.Working -> AppleProgressDialog(s.text)
        is BackupState.Done -> AppleDialog(
            title = s.title,
            message = s.message,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { app.backup.dismiss() }),
            onDismiss = { app.backup.dismiss() }
        )
        BackupState.Idle -> Unit
    }
}
