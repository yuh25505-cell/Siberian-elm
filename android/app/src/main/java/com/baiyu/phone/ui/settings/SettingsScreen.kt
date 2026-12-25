package com.baiyu.phone.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.StickerKind
import com.baiyu.phone.data.settings.ThemeMode
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar

/** onOpenStickers 传回的是要打开哪一种表情库（我的表情 / AI通用表情）。 */
@Composable
fun SettingsScreen(
    onOpenApi: () -> Unit,
    onOpenWorldBooks: () -> Unit,
    onOpenStickers: (String) -> Unit,
    onOpenCallRecords: () -> Unit
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val mode by app.themeSettings.mode.collectAsStateWithLifecycle()
    var background by rememberSaveable { mutableStateOf(false) }
    var passerby by rememberSaveable { mutableStateOf(false) }
    var sounds by rememberSaveable { mutableStateOf(false) }
    var errors by rememberSaveable { mutableStateOf(false) }
    var cloud by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = cloud) { cloud = false }
    if (cloud) {
        CloudBackupPage()
        return
    }
    BackHandler(enabled = background) { background = false }
    if (background) {
        BackgroundPage()
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        ScreenTopBar(title = "设置")
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            GroupedList {
                GroupedRow(text = "接口设置", onClick = onOpenApi)
                RowDivider()
                GroupedRow(text = "世界书", onClick = onOpenWorldBooks)
                RowDivider()
                GroupedRow(text = "通话记录", onClick = onOpenCallRecords)
                RowDivider()
                GroupedRow(text = "后台活动", onClick = { background = true })
                RowDivider()
                GroupedRow(text = "铃声和提示音", onClick = { sounds = true })
            }
            GroupedList {
                GroupedRow(text = "我的表情") { onOpenStickers(StickerKind.USER) }
                RowDivider()
                GroupedRow(text = "AI通用表情") { onOpenStickers(StickerKind.COMMON) }
                RowDivider()
                GroupedRow(text = "路人头像库", onClick = { passerby = true })
            }
            GroupedList {
                GroupedRow("跟随系统", mode == ThemeMode.SYSTEM) { app.themeSettings.set(ThemeMode.SYSTEM) }
                RowDivider()
                GroupedRow("日间", mode == ThemeMode.DAY) { app.themeSettings.set(ThemeMode.DAY) }
                RowDivider()
                GroupedRow("夜间", mode == ThemeMode.NIGHT) { app.themeSettings.set(ThemeMode.NIGHT) }
            }
            ImageCompressSection()
            BackupSection()
            MaintenanceSection()
            GroupedList {
                GroupedRow(text = "报错记录", onClick = { errors = true })
            }
            GroupedList {
                GroupedRow(text = "GitHub 云备份", onClick = { cloud = true })
            }
            PartialBackupSection()
        }
    }

    if (passerby) PasserbyLibraryDialog { passerby = false }
    if (sounds) SoundDialog { sounds = false }
    if (errors) ErrorLogDialog { errors = false }
}
