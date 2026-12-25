package com.baiyu.phone.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.ChatLookStore
import com.baiyu.phone.data.settings.SavedTemplate
import com.baiyu.phone.domain.template.DEFAULT_TEMPLATE
import com.baiyu.phone.domain.template.parseTemplate
import com.baiyu.phone.domain.template.writeTemplate
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/** 整页编辑模板。写错了不保存，原来能用的样子不变。saved 为空表示正在用默认模板。 */
@Composable
internal fun TemplateEditor(
    saved: String,
    onSave: (String) -> Unit,
    onClose: () -> Unit,
    default: String = DEFAULT_TEMPLATE,
    aiScope: String = ""
) {
    val context = LocalContext.current
    val app = context.applicationContext as BaiyuApp
    val store = remember { ChatLookStore.get(app) }
    val scope = rememberCoroutineScope()
    val start = saved.ifBlank { default }
    var text by rememberSaveable { mutableStateOf(start) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    var showLibrary by remember { mutableStateOf(false) }
    var showImages by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var asking by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }
    val leave: () -> Unit = {
        if (text == start) {
            onClose()
        } else {
            confirmLeave = true
        }
    }

    /** 检查模板写得对不对，不对就弹出第几行错了。 */
    fun check(source: String): Boolean = try {
        parseTemplate(source)
        true
    } catch (e: Exception) {
        error = e.message
        false
    }

    /** 把一张图片装饰写进模板最后面，位置和大小可以接着改。 */
    fun insertImage(name: String) {
        val end = text.lastIndexOf("</页面>")
        if (end < 0) {
            notice = "模板里找不到 </页面>"
        } else {
            val line = "  <装饰 类型=\"图片\" 内容=\"$name\" x=\"40\" y=\"10\" 宽=\"80\" 高=\"80\"/>\n"
            text = text.substring(0, end) + line + text.substring(end)
        }
    }

    /** 让 AI 按要求改当前模板，写好后放进编辑框，用户点“保存”才生效。 */
    fun askAi(wish: String) {
        writing = true
        scope.launch {
            try {
                text = writeTemplate(app.apiSettings.config.value, text, wish, aiScope)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                aiError = e.message ?: "请稍后再试"
            }
            writing = false
        }
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() }
            }.getOrNull()
            if (content.isNullOrBlank()) {
                notice = "读不出这个文件"
            } else if (check(content)) {
                text = content
            }
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)!!.use { it.write(text.toByteArray()) }
            }.isSuccess
            notice = if (ok) "已导出" else "导出失败"
        }
    }

    Dialog(
        onDismissRequest = leave,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                ScreenTopBar(
                    title = "页面模板",
                    leading = { TextButton(onClick = leave) { Text("取消", fontSize = 17.sp) } },
                    trailing = {
                        TextButton(onClick = {
                            if (check(text)) {
                                onSave(if (text.trim() == default) "" else text)
                                onClose()
                            }
                        }) { Text("保存", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                    }
                )
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    readOnly = writing,
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        fontFamily = FontFamily.Monospace
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(12.dp)
                )
                TextButton(
                    onClick = {
                        if (app.apiSettings.config.value.ready) asking = true else notice = "还没设置接口"
                    },
                    enabled = !writing,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (writing) "生成中…" else "AI 帮写", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton(onClick = { showLibrary = true }) { Text("我的模板", fontSize = 15.sp) }
                    TextButton(onClick = { if (check(text)) naming = true }) { Text("存为模板", fontSize = 15.sp) }
                    TextButton(onClick = { showImages = true }) { Text("图片", fontSize = 15.sp) }
                    TextButton(onClick = { importer.launch("text/*") }) { Text("导入", fontSize = 15.sp) }
                    TextButton(onClick = { exporter.launch("页面模板.txt") }) { Text("导出", fontSize = 15.sp) }
                }
            }
        }
    }

    if (asking) {
        AppleInputDialog(
            title = "想要什么样子",
            initial = "",
            confirmText = "生成",
            multiline = true,
            onConfirm = {
                val wish = it.trim()
                if (wish.isNotEmpty()) {
                    asking = false
                    askAi(wish)
                }
            },
            onDismiss = { asking = false }
        )
    }
    aiError?.let {
        AppleDialog(
            title = "没写成",
            message = it,
            onDismiss = { aiError = null },
            actions = listOf(AppleAction("好") { aiError = null })
        )
    }
    if (showLibrary) {
        TemplateLibrary(
            store = store,
            onUse = {
                text = it
                showLibrary = false
            },
            onClose = { showLibrary = false }
        )
    }
    if (showImages) {
        TemplateImages(
            onInsert = {
                showImages = false
                insertImage(it)
            },
            onClose = { showImages = false }
        )
    }
    if (naming) {
        AppleInputDialog(
            title = "模板名字",
            initial = "",
            confirmText = "保存",
            multiline = false,
            onConfirm = {
                val name = it.trim()
                if (name.isNotEmpty()) {
                    store.saveTemplate(name, text)
                    naming = false
                }
            },
            onDismiss = { naming = false }
        )
    }
    notice?.let {
        AppleDialog(
            title = it,
            onDismiss = { notice = null },
            actions = listOf(AppleAction("好") { notice = null })
        )
    }
    error?.let {
        AppleDialog(
            title = "模板有错",
            message = it,
            onDismiss = { error = null },
            actions = listOf(AppleAction("好") { error = null })
        )
    }
    if (confirmLeave) {
        AppleDialog(
            title = "放弃修改？",
            message = "刚改的内容不会保存",
            onDismiss = { confirmLeave = false },
            actions = listOf(
                AppleAction("取消") { confirmLeave = false },
                AppleAction("放弃", AppleAction.Style.Destructive) { onClose() }
            )
        )
    }
}

/** 存起来的模板列表：点一套可以使用或删除。 */
@Composable
private fun TemplateLibrary(store: ChatLookStore, onUse: (String) -> Unit, onClose: () -> Unit) {
    val looks by store.value.collectAsStateWithLifecycle()
    var picked by remember { mutableStateOf<SavedTemplate?>(null) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                ScreenTopBar(
                    title = "我的模板",
                    leading = { TextButton(onClick = onClose) { Text("完成", fontSize = 17.sp) } }
                )
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
                    if (looks.library.isNotEmpty()) {
                        GroupedList {
                            looks.library.forEachIndexed { index, item ->
                                if (index > 0) RowDivider()
                                GroupedValueRow(item.name, "") { picked = item }
                            }
                        }
                    }
                }
            }
        }
    }

    picked?.let { item ->
        AppleDialog(
            title = item.name,
            onDismiss = { picked = null },
            actions = listOf(
                AppleAction("使用", AppleAction.Style.Bold) {
                    picked = null
                    onUse(item.text)
                },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.removeTemplate(item.name)
                    picked = null
                },
                AppleAction("取消") { picked = null }
            )
        )
    }
}
