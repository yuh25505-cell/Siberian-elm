package com.baiyu.phone.ui.settings

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

/** 设置页里的“导出备份 / 导入备份 / 清空全部数据”。导入和清空都要确认后才执行。 */
@Composable
fun BackupSection() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val state by app.backup.state.collectAsStateWithLifecycle()
    var pending by rememberSaveable { mutableStateOf<Uri?>(null) }
    // 0 不弹窗，1 第一次确认，2 第二次确认
    var resetStep by remember { mutableStateOf(0) }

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
    GroupedList {
        GroupedRow("清空全部数据") { resetStep = 1 }
    }

    if (resetStep > 0) {
        AppleDialog(
            title = if (resetStep == 1) "清空全部数据？" else "清空后找不回来，软件会自动关闭，确定吗？",
            actions = listOf(
                AppleAction("取消") { resetStep = 0 },
                AppleAction(if (resetStep == 1) "继续" else "清空", AppleAction.Style.Destructive) {
                    if (resetStep == 1) {
                        resetStep = 2
                    } else {
                        resetStep = 0
                        // 系统自带的“清除应用数据”：数据库、设置、图片一次清干净
                        (app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager)
                            .clearApplicationUserData()
                    }
                }
            ),
            onDismiss = { resetStep = 0 }
        )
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
