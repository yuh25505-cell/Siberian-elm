package com.baiyu.phone.ui.desktop

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.HomePreset
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar

/** 主屏幕预设：把桌面现在的样子存起来，以后一键换回来；可以覆盖、重命名、删除。 */
@Composable
fun PresetScreen() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val list by app.desktop.presets.value.collectAsStateWithLifecycle()
    var naming by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<HomePreset?>(null) }
    var renaming by remember { mutableStateOf<HomePreset?>(null) }
    var updating by remember { mutableStateOf<HomePreset?>(null) }
    var deleting by remember { mutableStateOf<HomePreset?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            message = try {
                withContext(Dispatchers.IO) {
                    val text = app.desktop.presets.exportOne(exporting) ?: error("预设不存在")
                    val out = context.contentResolver.openOutputStream(uri, "wt") ?: error("无法写入文件")
                    out.use { it.write(text.toByteArray()) }
                }
                "导出成功"
            } catch (e: Exception) {
                "导出失败：${e.message}"
            }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            message = try {
                withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri) ?: error("无法读取文件")
                    app.desktop.presets.importOne(input.use { it.readBytes().decodeToString() })
                }
                "导入成功"
            } catch (e: Exception) {
                "导入失败：${e.message}"
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        ScreenTopBar(title = "主屏幕预设")
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            GroupedList {
                GroupedActionRow("保存当前布局为新预设") { naming = true }
                RowDivider()
                GroupedActionRow("从文件导入") { importer.launch("*/*") }
            }
            if (list.isNotEmpty()) {
                GroupedList {
                    list.forEachIndexed { i, p ->
                        if (i > 0) RowDivider()
                        GroupedRow(p.name) { picked = p }
                    }
                }
            }
        }
    }

    if (naming) {
        AppleInputDialog(
            title = "预设名称",
            initial = "",
            confirmText = "保存",
            onConfirm = {
                app.desktop.saveCurrentAsPreset(it.trim())
                naming = false
                message = "预设已保存"
            },
            onDismiss = { naming = false }
        )
    }

    picked?.let { p ->
        AppleDialog(
            title = p.name,
            actions = listOf(
                AppleAction("应用", AppleAction.Style.Bold) {
                    app.desktop.applyPreset(p.id)
                    picked = null
                    message = "已应用"
                },
                AppleAction("用当前布局覆盖") {
                    updating = p
                    picked = null
                },
                AppleAction("重命名") {
                    renaming = p
                    picked = null
                },
                AppleAction("导出成文件") {
                    exporting = p.id
                    picked = null
                    exporter.launch("主屏幕预设-${p.name}.json")
                },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    deleting = p
                    picked = null
                },
                AppleAction("取消") { picked = null }
            ),
            onDismiss = { picked = null }
        )
    }

    renaming?.let { p ->
        AppleInputDialog(
            title = "重命名",
            initial = p.name,
            confirmText = "确定",
            onConfirm = {
                app.desktop.presets.rename(p.id, it.trim())
                renaming = null
            },
            onDismiss = { renaming = null }
        )
    }

    updating?.let { p ->
        AppleDialog(
            title = "确认更新",
            message = "确定要用当前的主屏幕布局覆盖预设“${p.name}”吗？",
            actions = listOf(
                AppleAction("取消") { updating = null },
                AppleAction("覆盖", AppleAction.Style.Destructive) {
                    app.desktop.updatePreset(p.id)
                    updating = null
                    message = "预设已更新"
                }
            ),
            onDismiss = { updating = null }
        )
    }

    deleting?.let { p ->
        AppleDialog(
            title = "确认删除",
            message = "确定要删除预设“${p.name}”吗？",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    app.desktop.presets.delete(p.id)
                    deleting = null
                }
            ),
            onDismiss = { deleting = null }
        )
    }

    message?.let { text ->
        AppleDialog(
            title = text,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }),
            onDismiss = { message = null }
        )
    }
}
