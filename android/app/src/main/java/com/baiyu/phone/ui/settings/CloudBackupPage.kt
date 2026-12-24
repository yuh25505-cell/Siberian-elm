package com.baiyu.phone.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.CloudStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.FieldRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.GroupedSwitchRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar

/** GitHub 云备份：填仓库信息、手动上传和恢复、自动备份。 */
@Composable
internal fun CloudBackupPage() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = remember { CloudStore.get(app) }
    val config by store.config.collectAsStateWithLifecycle()
    var askRestore by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        ScreenTopBar(title = "GitHub 云备份")
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            GroupedList {
                FieldRow("Token", config.token, KeyboardType.Password, secret = true) {
                    store.save(config.copy(token = it))
                }
                RowDivider()
                FieldRow("用户名", config.user) { store.save(config.copy(user = it)) }
                RowDivider()
                FieldRow("仓库名", config.repo) { store.save(config.copy(repo = it)) }
                RowDivider()
                FieldRow("路径", config.path) { store.save(config.copy(path = it)) }
            }
            GroupedList {
                GroupedSwitchRow("自动备份", config.auto) { store.save(config.copy(auto = it)) }
                if (config.auto) {
                    RowDivider()
                    FieldRow("间隔分钟", config.interval, KeyboardType.Number) {
                        store.save(config.copy(interval = it))
                    }
                }
            }
            GroupedList {
                GroupedRow("立即上传") { app.backup.cloudUpload() }
                RowDivider()
                GroupedRow("从云端恢复") { askRestore = true }
            }
        }
    }

    if (askRestore) {
        AppleDialog(
            title = "从云端恢复会覆盖现在所有内容，确定吗？",
            actions = listOf(
                AppleAction("取消") { askRestore = false },
                AppleAction("覆盖", AppleAction.Style.Destructive) {
                    askRestore = false
                    app.backup.cloudRestore()
                }
            ),
            onDismiss = { askRestore = false }
        )
    }

    BackupStateDialogs()
}
