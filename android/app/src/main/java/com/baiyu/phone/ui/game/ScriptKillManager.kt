package com.baiyu.phone.ui.game

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.domain.game.ScriptKillLibrary
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

private val LinkBlue = Color(0xFF007AFF)
private val DangerRed = Color(0xFFFF3B30)

/** 结果提示：标题和可选说明。 */
private data class SkNotice(val title: String, val message: String? = null)

@Composable
private fun SkNoticeDialog(notice: SkNotice, onDismiss: () -> Unit) {
    AppleDialog(
        title = notice.title,
        message = notice.message,
        onDismiss = onDismiss,
        actions = listOf(AppleAction("好", AppleAction.Style.Bold) { onDismiss() })
    )
}

/** 自定义剧本列表：点一下编辑，长按导出或删除。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ScriptKillManager(onClose: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val store = remember { KkStore.get(context) }
    val monitors by store.monitors.collectAsStateWithLifecycle()
    val scripts = ScriptKillLibrary.list(monitors)
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var adding by remember { mutableStateOf(false) }
    var generating by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf<JSONObject?>(null) }
    var deleting by remember { mutableStateOf<JSONObject?>(null) }
    var exporting by remember { mutableStateOf<JSONObject?>(null) }
    var notice by remember { mutableStateOf<SkNotice?>(null) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val script = exporting
        exporting = null
        if (uri != null && script != null) {
            notice = try {
                val out = context.contentResolver.openOutputStream(uri, "wt") ?: error("无法写入文件")
                out.use { it.write(ScriptKillLibrary.export(script).toByteArray()) }
                SkNotice("导出成功", "剧本《${script.optString("name")}》已成功导出！")
            } catch (e: Exception) {
                SkNotice("导出失败", "发生错误: ${e.message}")
            }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            notice = try {
                val input = context.contentResolver.openInputStream(uri) ?: error("无法读取文件")
                val text = input.use { it.readBytes().decodeToString() }
                val script = ScriptKillLibrary.parse(text, scripts)
                ScriptKillLibrary.save(store, script)
                SkNotice("导入成功", "剧本《${script.optString("name")}》已成功导入！")
            } catch (e: Exception) {
                SkNotice("导入失败", "解析文件时出错: ${e.message}")
            }
        }
    }

    editing?.let { script ->
        ScriptEditor(script, onCancel = { editing = null }) { saved ->
            val existed = scripts.any { it.optString("id") == saved.optString("id") }
            ScriptKillLibrary.save(store, saved)
            editing = null
            notice = SkNotice(if (existed) "剧本更新成功！" else "新剧本保存成功！")
        }
        return
    }

    BackHandler(onBack = onClose)
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding()) {
        TopRow("剧本库", "返回", onClose, "添加") { adding = true }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (scripts.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
                        Text("还没有自定义剧本", color = colors.onSurfaceVariant, fontSize = 15.sp)
                    }
                }
            }
            items(scripts, key = { it.optString("id") }) { s ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surface)
                        .combinedClickable(onClick = { editing = s }, onLongClick = { chosen = s })
                        .padding(14.dp)
                ) {
                    Text(s.optString("name"), color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        s.optString("storyBackground"), color = colors.onSurfaceVariant, fontSize = 14.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (adding) {
        AppleDialog(
            title = "添加剧本",
            onDismiss = { adding = false },
            actions = listOf(
                AppleAction("新建") {
                    adding = false
                    editing = ScriptKillLibrary.build(newId(), "", "", emptyList(), emptyList(), "")
                },
                AppleAction("AI 生成") { adding = false; generating = true },
                AppleAction("导入") { adding = false; importer.launch("*/*") },
                AppleAction("取消", AppleAction.Style.Bold) { adding = false }
            )
        )
    }
    if (generating) {
        GenerateDialog(scripts, onDismiss = { generating = false }) {
            ScriptKillLibrary.save(store, it)
            generating = false
            notice = SkNotice("剧本《${it.optString("name")}》已成功保存到你的自定义剧本库中！")
        }
    }
    chosen?.let { s ->
        AppleDialog(
            title = s.optString("name"),
            onDismiss = { chosen = null },
            actions = listOf(
                AppleAction("导出剧本") {
                    chosen = null
                    exporting = s
                    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    exporter.launch("[剧本杀]${s.optString("name")}-$date.json")
                },
                AppleAction("删除剧本", AppleAction.Style.Destructive) { chosen = null; deleting = s },
                AppleAction("取消", AppleAction.Style.Bold) { chosen = null }
            )
        )
    }
    deleting?.let { s ->
        AppleDialog(
            title = "删除剧本",
            message = "确定要永久删除自定义剧本《${s.optString("name")}》吗？",
            onDismiss = { deleting = null },
            actions = listOf(
                AppleAction("取消") { deleting = null },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    ScriptKillLibrary.delete(store, s.optString("id"))
                    deleting = null
                    notice = SkNotice("剧本已删除。")
                }
            )
        )
    }
    notice?.let { SkNoticeDialog(it) { notice = null } }
}

@Composable
private fun ScriptEditor(script: JSONObject, onCancel: () -> Unit, onSave: (JSONObject) -> Unit) {
    var name by remember { mutableStateOf(script.optString("name")) }
    var background by remember { mutableStateOf(script.optString("storyBackground")) }
    var truth by remember { mutableStateOf(script.optString("truth")) }
    var roles by remember { mutableStateOf(ScriptKillLibrary.roles(script)) }
    var clues by remember { mutableStateOf(ScriptKillLibrary.clues(script)) }
    var roleAt by remember { mutableStateOf<Int?>(null) }
    var clueAt by remember { mutableStateOf<Int?>(null) }
    var warning by remember { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme

    BackHandler(onBack = onCancel)
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        TopRow(if (script.optString("name").isBlank()) "新剧本" else "编辑剧本", "取消", onCancel, "保存") {
            when {
                name.isBlank() || background.isBlank() || truth.isBlank() -> warning = "剧本名称、故事背景和最终真相都不能为空！"
                roles.isEmpty() -> warning = "请至少添加一个角色！"
                else -> onSave(
                    ScriptKillLibrary.build(script.optString("id"), name.trim(), background.trim(), roles, clues, truth.trim())
                )
            }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Input(name, "剧本名称", colors.surface) { name = it }
            Input(background, "故事背景", colors.surface, lines = 4) { background = it }
            Section("角色") { roleAt = -1 }
            roles.forEachIndexed { i, r ->
                ItemRow(
                    r.optString("name") + if (r.optBoolean("isKiller")) " 🔪" else "",
                    r.optString("description"),
                    onClick = { roleAt = i },
                    onDelete = { roles = roles.filterIndexed { n, _ -> n != i } }
                )
            }
            Section("线索") { clueAt = -1 }
            clues.forEachIndexed { i, c ->
                ItemRow(
                    "线索 ${i + 1} · ${c.optString("owner")}",
                    c.optString("description"),
                    onClick = { clueAt = i },
                    onDelete = { clues = clues.filterIndexed { n, _ -> n != i } }
                )
            }
            Input(truth, "最终真相", colors.surface, lines = 4) { truth = it }
        }
    }

    roleAt?.let { at ->
        RoleDialog(
            roles.getOrNull(at),
            onDismiss = { roleAt = null },
            onBlank = { warning = "角色名称不能为空！" }
        ) { role ->
            roles = if (at < 0) roles + role else roles.mapIndexed { n, old -> if (n == at) role else old }
            roleAt = null
        }
    }
    clueAt?.let { at ->
        ClueDialog(
            clues.getOrNull(at),
            roles.map { it.optString("name") },
            onDismiss = { clueAt = null },
            onBlank = { warning = "线索描述不能为空！" }
        ) { clue ->
            clues = if (at < 0) clues + clue else clues.mapIndexed { n, old -> if (n == at) clue else old }
            clueAt = null
        }
    }
    warning?.let { SkNoticeDialog(SkNotice(it)) { warning = null } }
}

@Composable
private fun RoleDialog(role: JSONObject?, onDismiss: () -> Unit, onBlank: () -> Unit, onSave: (JSONObject) -> Unit) {
    var name by remember { mutableStateOf(role?.optString("name").orEmpty()) }
    var description by remember { mutableStateOf(role?.optString("description").orEmpty()) }
    var storyline by remember { mutableStateOf(role?.optString("storyline").orEmpty()) }
    var tasks by remember { mutableStateOf(role?.optString("tasks").orEmpty()) }
    var killer by remember { mutableStateOf(role?.optBoolean("isKiller") ?: false) }
    val field = MaterialTheme.colorScheme.background
    FormDialog(
        if (role == null) "添加角色" else "编辑角色", "保存", true, onDismiss,
        {
            if (name.isBlank()) {
                onBlank()
            } else {
                onSave(
                    JSONObject().put("name", name.trim()).put("description", description.trim())
                        .put("storyline", storyline.trim()).put("tasks", tasks.trim()).put("isKiller", killer)
                )
            }
        }
    ) {
        Input(name, "角色名称", field) { name = it }
        Input(description, "角色简介", field, lines = 2) { description = it }
        Input(storyline, "故事线", field, lines = 3) { storyline = it }
        Input(tasks, "秘密任务", field, lines = 2) { tasks = it }
        ToggleRow("凶手", killer) { killer = it }
    }
}

@Composable
private fun ClueDialog(
    clue: JSONObject?,
    roles: List<String>,
    onDismiss: () -> Unit,
    onBlank: () -> Unit,
    onSave: (JSONObject) -> Unit
) {
    var owner by remember { mutableStateOf(clue?.optString("owner") ?: "公共") }
    var description by remember { mutableStateOf(clue?.optString("description").orEmpty()) }
    var key by remember { mutableStateOf(clue?.optBoolean("isKey") ?: false) }
    val colors = MaterialTheme.colorScheme
    FormDialog(
        if (clue == null) "添加线索" else "编辑线索", "保存", true, onDismiss,
        {
            if (description.isBlank()) onBlank()
            else onSave(JSONObject().put("owner", owner).put("description", description.trim()).put("isKey", key))
        }
    ) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(colors.background)) {
            (listOf("公共") + roles).distinct().forEach { option ->
                Row(Modifier.fillMaxWidth().clickable { owner = option }.padding(10.dp)) {
                    Text(
                        if (option == "公共") "公共线索" else "角色: $option",
                        color = colors.onSurface, fontSize = 15.sp, modifier = Modifier.weight(1f)
                    )
                    if (owner == option) Text("✓", color = LinkBlue, fontSize = 15.sp)
                }
            }
        }
        Input(description, "线索描述", colors.background, lines = 3) { description = it }
        ToggleRow("关键线索", key) { key = it }
    }
}

@Composable
private fun GenerateDialog(existing: List<JSONObject>, onDismiss: () -> Unit, onSave: (JSONObject) -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    var players by remember { mutableStateOf(4) }
    var elements by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<JSONObject?>(null) }
    var notice by remember { mutableStateOf<SkNotice?>(null) }

    fun generate() {
        val cfg = app.apiSettings.config.value
        if (elements.isBlank()) {
            notice = SkNotice("请输入剧本的核心要素！")
            return
        }
        if (!cfg.ready) {
            notice = SkNotice("请先配置接口")
            return
        }
        busy = true
        result = null
        scope.launch {
            try {
                result = ScriptKillLibrary.parse(ScriptKillLibrary.generate(cfg, players, elements.trim(), summary.trim()), existing)
                notice = SkNotice("生成成功！", "剧本已生成，请在下方预览。如果满意，可以点击保存。")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = SkNotice("生成失败", "发生了一个错误：\n${e.message}")
            } finally {
                busy = false
            }
        }
    }

    FormDialog(
        "AI 生成剧本", "保存", result != null && !busy, onDismiss,
        { result?.let(onSave) }
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(colors.background).padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("玩家人数", color = colors.onSurface, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text("−", color = LinkBlue, fontSize = 22.sp, modifier = Modifier.clickable(enabled = players > 2) { players-- }.padding(horizontal = 16.dp, vertical = 6.dp))
            Text("$players", color = colors.onSurface, fontSize = 15.sp)
            Text("＋", color = LinkBlue, fontSize = 20.sp, modifier = Modifier.clickable(enabled = players < 8) { players++ }.padding(horizontal = 16.dp, vertical = 6.dp))
        }
        Input(elements, "核心要素", colors.background, lines = 2) { elements = it }
        Input(summary, "剧情梗概", colors.background, lines = 3) { summary = it }
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(LinkBlue)
                .clickable(enabled = !busy) { generate() }.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) { Text(if (busy) "生成中…" else "生成", color = Color.White, fontSize = 16.sp) }
        result?.let { Text(it.toString(2), color = colors.onSurface, fontSize = 13.sp) }
    }
    notice?.let { SkNoticeDialog(it) { notice = null } }
}

/** 居中的苹果样式表单弹窗。 */
@Composable
private fun FormDialog(
    title: String,
    confirm: String,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(14.dp)).background(colors.surface)) {
            Text(
                title, color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 18.dp)
            )
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
            HorizontalDivider()
            Row(Modifier.fillMaxWidth()) {
                Box(Modifier.weight(1f).clickable(onClick = onDismiss).padding(12.dp), contentAlignment = Alignment.Center) {
                    Text("取消", color = LinkBlue, fontSize = 17.sp)
                }
                Box(Modifier.weight(1f).clickable(enabled = enabled, onClick = onConfirm).padding(12.dp), contentAlignment = Alignment.Center) {
                    Text(confirm, color = LinkBlue.copy(alpha = if (enabled) 1f else 0.4f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun TopRow(title: String, left: String, onLeft: () -> Unit, right: String, onRight: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text(left, color = LinkBlue, fontSize = 17.sp, modifier = Modifier.align(Alignment.CenterStart).clickable(onClick = onLeft).padding(12.dp))
        Text(title, color = MaterialTheme.colorScheme.onBackground, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.Center))
        Text(right, color = LinkBlue, fontSize = 17.sp, modifier = Modifier.align(Alignment.CenterEnd).clickable(onClick = onRight).padding(12.dp))
    }
}

@Composable
private fun Input(value: String, hint: String, background: Color, lines: Int = 1, onChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(background).padding(12.dp)) {
        if (value.isEmpty()) Text(hint, color = colors.onSurfaceVariant, fontSize = 15.sp)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = lines == 1,
            minLines = lines,
            textStyle = TextStyle(color = colors.onSurface, fontSize = 15.sp),
            cursorBrush = SolidColor(LinkBlue),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun Section(title: String, onAdd: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = MaterialTheme.colorScheme.onBackground, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text("添加", color = LinkBlue, fontSize = 16.sp, modifier = Modifier.clickable(onClick = onAdd).padding(8.dp))
    }
}

@Composable
private fun ItemRow(title: String, detail: String, onClick: () -> Unit, onDelete: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surface).clickable(onClick = onClick).padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Text(title, color = colors.onSurface, fontSize = 16.sp)
            Text(detail, color = colors.onSurfaceVariant, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("删除", color = DangerRed, fontSize = 15.sp, modifier = Modifier.clickable(onClick = onDelete).padding(12.dp))
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF34C759), checkedThumbColor = Color.White)
        )
    }
}
