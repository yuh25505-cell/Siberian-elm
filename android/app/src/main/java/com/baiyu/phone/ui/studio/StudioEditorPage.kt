package com.baiyu.phone.ui.studio

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.studio.StudioScript
import com.baiyu.phone.data.studio.StudioScriptFile
import com.baiyu.phone.data.studio.StudioStore
import com.baiyu.phone.domain.studio.StudioRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

/** 剧本编辑页。script 为空就是新建。onDone 是保存或删除完成后带着提示返回。 */
@Composable
internal fun StudioEditorPage(script: StudioScript?, onDone: (String) -> Unit, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val ctx = LocalContext.current
    val store = remember { StudioStore.get(app) }
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(script?.name.orEmpty()) }
    var background by rememberSaveable { mutableStateOf(script?.background.orEmpty()) }
    var goal by rememberSaveable { mutableStateOf(script?.goal.orEmpty()) }
    var opening by rememberSaveable { mutableStateOf(script?.opening.orEmpty()) }
    var char1 by rememberSaveable { mutableStateOf(script?.char1.orEmpty()) }
    var char2 by rememberSaveable { mutableStateOf(script?.char2.orEmpty()) }
    var working by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    BackHandler { onClose() }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null && script != null) {
            message = runCatching {
                ctx.contentResolver.openOutputStream(uri)!!.use { it.write(StudioScriptFile.write(script).toByteArray()) }
                "剧本导出成功！"
            }.getOrElse { "导出失败：${it.message}" }
        }
    }

    fun save() {
        val n = name.trim().ifBlank { "未命名剧本" }
        if (background.isBlank() || goal.isBlank() || char1.isBlank() || char2.isBlank()) {
            message = "除了开场白，所有字段均为必填项哦！"
            return
        }
        store.saveScript(
            StudioScript(script?.id ?: UUID.randomUUID().toString(), n, background.trim(), goal.trim(), opening.trim(), char1.trim(), char2.trim())
        )
        onDone("剧本已保存！")
    }

    fun aiFill() {
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) {
            message = "请先配置接口"
            return
        }
        working = true
        scope.launch {
            try {
                val got = StudioRunner(ChatClient()).fillScript(
                    cfg,
                    mapOf("name" to name.trim(), "background" to background.trim(), "goal" to goal.trim(),
                        "openingRemark" to opening.trim(), "char1" to char1.trim(), "char2" to char2.trim()),
                )
                if (name.isBlank()) name = got["name"].orEmpty()
                if (background.isBlank()) background = got["background"].orEmpty()
                if (goal.isBlank()) goal = got["goal"].orEmpty()
                if (opening.isBlank()) opening = got["openingRemark"].orEmpty()
                if (char1.isBlank()) char1 = got["char1"].orEmpty()
                if (char2.isBlank()) char2 = got["char2"].orEmpty()
                message = "剧本已由AI填充完毕！"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "生成失败：${e.message}"
            } finally {
                working = false
            }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        StudioHeader(
            if (script == null) "新增剧本" else "编辑剧本",
            left = "‹",
            onLeft = onClose,
            right = listOf("保存" to { save() }),
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StudioButton("AI 帮我写", filled = false) { aiFill() }
            StudioField("剧本名称", name) { name = it }
            StudioField("故事背景", background, minLines = 4) { background = it }
            StudioField("故事目标", goal, minLines = 2) { goal = it }
            StudioField("开场白", opening, minLines = 3) { opening = it }
            StudioField("人物1身份背景", char1, minLines = 3) { char1 = it }
            StudioField("人物2身份背景", char2, minLines = 3) { char2 = it }
            if (script != null) {
                StudioButton("导出剧本", filled = false) { exportLauncher.launch(StudioScriptFile.fileName(script)) }
                StudioButton("删除剧本", filled = false, danger = true) { confirmDelete = true }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (working) AppleProgressDialog("AI剧本娘正在奋笔疾书中...")
    message?.let {
        AppleDialog(title = it, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }), onDismiss = { message = null })
    }
    if (confirmDelete && script != null) {
        AppleDialog(
            title = "确定要永久删除剧本《${script.name}》吗？",
            message = "此操作不可恢复。",
            actions = listOf(
                AppleAction("取消") { confirmDelete = false },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    store.deleteScript(script.id)
                    confirmDelete = false
                    onDone("剧本已删除。")
                },
            ),
            onDismiss = { confirmDelete = false },
        )
    }
}
