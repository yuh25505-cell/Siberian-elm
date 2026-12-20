package com.baiyu.phone.ui.settings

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.ThemeMode
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.ScreenTopBar

@Composable
fun SettingsScreen(onOpenApi: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val mode by app.themeSettings.mode.collectAsStateWithLifecycle()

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
            }
            GroupedList {
                GroupedRow("跟随系统", mode == ThemeMode.SYSTEM) { app.themeSettings.set(ThemeMode.SYSTEM) }
                GroupedRow("日间", mode == ThemeMode.DAY) { app.themeSettings.set(ThemeMode.DAY) }
                GroupedRow("夜间", mode == ThemeMode.NIGHT) { app.themeSettings.set(ThemeMode.NIGHT) }
            }
        }
    }
}
