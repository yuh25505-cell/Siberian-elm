package com.baiyu.phone.ui.fonts

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.FontPreset
import com.baiyu.phone.data.settings.FontStore
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar
import kotlinx.coroutines.launch

private sealed interface Step {
    data object PickSource : Step
    data object AskUrl : Step
    data class AskName(val url: String?, val uri: Uri?, val suggest: String) : Step
}

/** 字体预设：10 个卡槽，空槽可以用网址或本地文件放进来，已有的可以应用或删除，最后能恢复默认字体。 */
@Composable
fun FontScreen() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val state by app.fonts.value.collectAsStateWithLifecycle()
    val family = remember(state) { app.fonts.family(state) }

    var step by remember { mutableStateOf<Step?>(null) }
    var menuFor by remember { mutableStateOf<FontPreset?>(null) }
    var deleting by remember { mutableStateOf<FontPreset?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) step = Step.AskName(null, uri, "")
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        ScreenTopBar(title = "字体预设")
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            GroupedList {
                repeat(FontStore.MAX) { i ->
                    if (i > 0) RowDivider()
                    val p = state.presets.getOrNull(i)
                    if (p != null) {
                        GroupedRow(p.name, p.id == state.appliedId) { menuFor = p }
                    } else {
                        GroupedRow("卡槽 ${i + 1} 为空") { step = Step.PickSource }
                    }
                }
            }
            GroupedList {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        "你好世界 Hello World",
                        fontSize = 20.sp,
                        fontFamily = family
                    )
                    Text(
                        "这是全局字体预览效果，12345。",
                        fontSize = 16.sp,
                        fontFamily = family,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
            GroupedList {
                GroupedActionRow("恢复默认字体") { app.fonts.reset() }
            }
        }
    }

    when (val s = step) {
        Step.PickSource -> AppleDialog(
            title = "添加字体",
            actions = listOf(
                AppleAction("网址上传") { step = Step.AskUrl },
                AppleAction("本地上传") {
                    step = null
                    picker.launch(arrayOf("*/*"))
                },
                AppleAction("取消", AppleAction.Style.Bold) { step = null }
            ),
            onDismiss = { step = null }
        )
        Step.AskUrl -> AppleInputDialog(
            title = "字体网址",
            initial = "",
            confirmText = "下一步",
            onConfirm = {
                val url = it.trim()
                if (url.startsWith("http")) {
                    step = Step.AskName(url, null, "")
                } else {
                    step = null
                    error = "请输入一个有效的网址"
                }
            },
            onDismiss = { step = null }
        )
        is Step.AskName -> AppleInputDialog(
            title = "给这个字体起个名字",
            initial = s.suggest,
            confirmText = "保存",
            onConfirm = { name ->
                step = null
                busy = true
                scope.launch {
                    val fail = when {
                        s.url != null -> app.fonts.addFromUrl(name.trim(), s.url)
                        s.uri != null -> app.fonts.addFromUri(name.trim(), s.uri)
                        else -> "没有字体"
                    }
                    busy = false
                    error = fail
                }
            },
            onDismiss = { step = null }
        )
        null -> Unit
    }

    menuFor?.let { p ->
        AppleDialog(
            title = p.name,
            actions = listOf(
                AppleAction("应用", AppleAction.Style.Bold) {
                    app.fonts.apply(p.id)
                    menuFor = null
                },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    deleting = p
                    menuFor = null
                },
                AppleAction("取消") { menuFor = null }
            ),
            onDismiss = { menuFor = null }
        )
    }
    deleting?.let { p ->
        AppleDialog(
            title = "确认删除",
            message = "确定要删除字体“${p.name}”吗？",
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    app.fonts.delete(p.id)
                    deleting = null
                }
            ),
            onDismiss = { deleting = null }
        )
    }
    error?.let { msg ->
        AppleDialog(
            title = msg,
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }),
            onDismiss = { error = null }
        )
    }
    if (busy) AppleProgressDialog("正在保存")
}
