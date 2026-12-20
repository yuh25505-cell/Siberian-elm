package com.ephone.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ephone.app.data.AppDb
import com.ephone.app.data.AppPrefs
import com.ephone.app.data.Backup
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    db: AppDb,
    prefs: AppPrefs,
    themeMode: Int,
    onThemeChange: (Int) -> Unit,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var proxyUrl by remember { mutableStateOf(prefs.proxyUrl) }
    var apiKey by remember { mutableStateOf(prefs.apiKey) }
    var model by remember { mutableStateOf(prefs.model) }
    var temperature by remember { mutableStateOf(prefs.temperature) }
    var themeSheet by remember { mutableStateOf(false) }
    var confirmImport by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }
    var pendingExport by remember { mutableStateOf("") }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(pendingExport.toByteArray()) }
                info = "备份已导出"
            } catch (e: Exception) {
                info = "导出失败：${e.message}"
            }
        }
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IllegalStateException("读不到文件")
                    Backup.restore(db, prefs, text)
                    proxyUrl = prefs.proxyUrl
                    apiKey = prefs.apiKey
                    model = prefs.model
                    temperature = prefs.temperature
                    onThemeChange(prefs.themeMode)
                    info = "备份已导入，当前内容已全部覆盖"
                } catch (e: Exception) {
                    info = "导入失败：${e.message}"
                }
            }
        }
    }

    val themeName = when (themeMode) {
        1 -> "日间"
        2 -> "夜间"
        else -> "跟随系统"
    }

    Column(Modifier.fillMaxSize().background(Ios.c.bg)) {
        IosTopBar("设置", onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IosField("接口地址", proxyUrl, { proxyUrl = it; prefs.proxyUrl = it })
            IosField("密钥", apiKey, { apiKey = it; prefs.apiKey = it }, secret = true)
            IosField("模型", model, { model = it; prefs.model = it })
            IosField("温度", temperature, { temperature = it; prefs.temperature = it })
            IosGroup {
                IosRow("外观", themeName) { themeSheet = true }
            }
            IosGroup {
                IosRow("导出备份") {
                    scope.launch {
                        pendingExport = Backup.export(db, prefs)
                        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date())
                        exporter.launch("EPhone备份-$stamp.json")
                    }
                }
                Sep()
                IosRow("导入备份（覆盖）", color = Ios.c.red) { confirmImport = true }
            }
        }
    }

    if (themeSheet) {
        IosActionSheet(
            actions = listOf(
                "跟随系统" to { onThemeChange(0); prefs.themeMode = 0 },
                "日间" to { onThemeChange(1); prefs.themeMode = 1 },
                "夜间" to { onThemeChange(2); prefs.themeMode = 2 },
            ),
            onDismiss = { themeSheet = false },
        )
    }
    if (confirmImport) {
        IosDialog(
            title = "导入备份",
            message = "会把现在所有内容全部覆盖掉，确定吗？",
            confirmText = "选择文件",
            onConfirm = {
                confirmImport = false
                importer.launch(arrayOf("*/*"))
            },
            dismissText = "取消",
            onDismiss = { confirmImport = false },
            destructive = true,
        )
    }
    info?.let { IosDialog("提示", it, "好", { info = null }, onDismiss = { info = null }) }
}
