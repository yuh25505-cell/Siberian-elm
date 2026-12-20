package com.baiyu.phone.ui.desktop

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.ThemeMode
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.GroupedSwitchRow
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar

private val TEXT_COLORS = listOf(
    "默认" to 0,
    "白色" to 0xFFFFFFFF.toInt(),
    "黑色" to 0xFF000000.toInt(),
    "粉色" to 0xFFFF6482.toInt(),
    "蓝色" to 0xFF0A84FF.toInt(),
    "黄色" to 0xFFFFD60A.toInt()
)

/** 外观设置：主屏幕壁纸、锁屏、自定义图标、主屏幕预设、图标和组件文字颜色、文字阴影、状态栏、日间/夜间/跟随系统。 */
@Composable
fun AppearanceScreen(onOpenMore: () -> Unit, onOpenIcons: () -> Unit, onOpenPresets: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val ds by app.desktop.value.collectAsStateWithLifecycle()
    val mode by app.themeSettings.mode.collectAsStateWithLifecycle()
    var askPassword by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) app.avatars.saveFromUri(uri)?.let { app.desktop.setWallpaper(it) }
    }
    val lockPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) app.avatars.saveFromUri(uri)?.let { app.desktop.setLockWallpaper(it) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        ScreenTopBar(title = "外观设置")
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            GroupedList {
                GroupedValueRow("主屏幕壁纸", if (ds.wallpaper.isBlank()) "默认" else "已设置") {
                    picker.launch("image/*")
                }
                if (ds.wallpaper.isNotBlank()) {
                    RowDivider()
                    GroupedActionRow("恢复默认壁纸", destructive = true) { app.desktop.setWallpaper("") }
                }
            }
            GroupedList {
                GroupedSwitchRow("启用锁屏界面", ds.lockEnabled) { app.desktop.setLockEnabled(it) }
                RowDivider()
                GroupedValueRow("锁屏密码", if (ds.lockPassword.isBlank()) "无" else "已设置") {
                    askPassword = true
                }
                if (ds.lockPassword.isNotBlank()) {
                    RowDivider()
                    GroupedActionRow("清除密码", destructive = true) { app.desktop.setLockPassword("") }
                }
                RowDivider()
                GroupedValueRow("锁屏壁纸", if (ds.lockWallpaper.isBlank()) "默认" else "已设置") {
                    lockPicker.launch("image/*")
                }
                if (ds.lockWallpaper.isNotBlank()) {
                    RowDivider()
                    GroupedActionRow("恢复默认锁屏壁纸", destructive = true) { app.desktop.setLockWallpaper("") }
                }
            }
            GroupedList {
                GroupedRow("自定义图标", onClick = onOpenIcons)
                RowDivider()
                GroupedRow("主屏幕预设", onClick = onOpenPresets)
            }
            GroupedList {
                TEXT_COLORS.forEachIndexed { i, (name, color) ->
                    if (i > 0) RowDivider()
                    GroupedRow(name, ds.textColor == color) { app.desktop.setTextColor(color) }
                }
            }
            GroupedList {
                GroupedSwitchRow("去除文字阴影", ds.noShadow) { app.desktop.setNoShadow(it) }
                RowDivider()
                GroupedSwitchRow("显示状态栏", ds.showStatusBar) { app.desktop.setShowStatusBar(it) }
            }
            GroupedList {
                GroupedRow("跟随系统", mode == ThemeMode.SYSTEM) { app.themeSettings.set(ThemeMode.SYSTEM) }
                RowDivider()
                GroupedRow("日间", mode == ThemeMode.DAY) { app.themeSettings.set(ThemeMode.DAY) }
                RowDivider()
                GroupedRow("夜间", mode == ThemeMode.NIGHT) { app.themeSettings.set(ThemeMode.NIGHT) }
            }
            GroupedList {
                GroupedRow("更多设置", onClick = onOpenMore)
            }
        }
    }

    if (askPassword) {
        AppleInputDialog(
            title = "设置锁屏密码",
            initial = ds.lockPassword,
            confirmText = "确定",
            onConfirm = {
                app.desktop.setLockPassword(it.trim().take(20))
                askPassword = false
            },
            onDismiss = { askPassword = false }
        )
    }
}
