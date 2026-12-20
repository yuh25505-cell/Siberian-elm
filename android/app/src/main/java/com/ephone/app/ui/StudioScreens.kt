package com.ephone.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ephone.app.data.AiClient
import com.ephone.app.data.AppDb
import com.ephone.app.data.AppPrefs
import com.ephone.app.data.Backup
import com.ephone.app.data.StudioHistory
import com.ephone.app.data.StudioScript
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val StudioPurple = Color(0xFFAF52DE)

@Composable
fun StudioListScreen(
    db: AppDb,
    onBack: () -> Unit,
    onEdit: (Long?) -> Unit,
    onHistory: () -> Unit,
) {
    val scripts by db.studio().scripts().collectAsState(initial = emptyList())
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IllegalStateException("读不到文件")
                    val root = JSONObject(text)
                    val data = if (root.optString("type") == "EPhone_Studio_Script" && root.has("data")) {
                        root.getJSONObject("data")
                    } else {
                        root
                    }
                    if (!data.has("name") || !data.has("storyBackground")) {
                        throw IllegalStateException("文件格式不对，缺少必要内容")
                    }
                    val s = Backup.scriptFromJson(data, false)
                    db.studio().saveScript(s.copy(name = s.name + " (导入)"))
                    info = "剧本《${s.name}》导入成功"
                } catch (e: Exception) {
                    info = "导入失败：${e.message}"
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Ios.c.bg)) {
        IosTopBar(
            "小剧场",
            onBack,
            trailing = {
                IosTextButton("记录", StudioPurple, onHistory)
                IosTextButton("＋", StudioPurple) { sheet = true }
            },
        )
        if (scripts.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                T("还没有剧本，点右上角＋创建", color = Ios.c.secondary)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(scripts, key = { it.id }) { s ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Ios.c.card)
                            .tap { onEdit(s.id) },
                    ) {
                        Box(Modifier.width(5.dp).fillMaxHeight().background(StudioPurple))
                        Column(Modifier.padding(16.dp)) {
                            T(s.name.ifBlank { "未命名剧本" }, weight = FontWeight.SemiBold, maxLines = 1)
                            Spacer(Modifier.height(6.dp))
                            T("🎯 ${s.storyGoal.ifBlank { "暂无目标" }}", size = 14, color = Ios.c.secondary, maxLines = 2)
                        }
                    }
                }
            }
        }
    }

    if (sheet) {
        IosActionSheet(
            actions = listOf(
                "新建剧本" to { onEdit(null) },
                "导入剧本文件" to { importer.launch(arrayOf("*/*")) },
            ),
            onDismiss = { sheet = false },
        )
    }
    info?.let { IosDialog("提示", it, "好", { info = null }, onDismiss = { info = null }) }
}

@Composable
fun StudioEditorScreen(id: Long?, db: AppDb, prefs: AppPrefs, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var bg by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf("") }
    var opening by remember { mutableStateOf("") }
    var c1 by remember { mutableStateOf("") }
    var c2 by remember { mutableStateOf("") }
    var info by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf("") }
    var exportName by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        if (id != null) {
            db.studio().script(id)?.let {
                name = it.name
                bg = it.storyBackground
                goal = it.storyGoal
                opening = it.openingRemark
                c1 = it.character1Identity
                c2 = it.character2Identity
            }
        }
    }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(pendingExport.toByteArray()) }
                info = "剧本已导出"
            } catch (e: Exception) {
                info = "导出失败：${e.message}"
            }
        }
    }

    fun current() = StudioScript(
        id = id ?: 0,
        name = name.trim().ifBlank { "未命名剧本" },
        storyBackground = bg.trim(),
        storyGoal = goal.trim(),
        openingRemark = opening.trim(),
        character1Identity = c1.trim(),
        character2Identity = c2.trim(),
    )

    Column(Modifier.fillMaxSize().background(Ios.c.bg).imePadding()) {
        IosTopBar(
            if (id == null) "新增剧本" else "编辑剧本",
            onBack,
            trailing = {
                IosTextButton("保存", StudioPurple) {
                    val s = current()
                    if (s.storyBackground.isBlank() || s.storyGoal.isBlank() ||
                        s.character1Identity.isBlank() || s.character2Identity.isBlank()
                    ) {
                        info = "除了开场白，其他都要填哦"
                    } else {
                        scope.launch {
                            db.studio().saveScript(s)
                            saved = true
                        }
                    }
                }
            },
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IosField("剧本名称", name, { name = it })
            IosField("故事背景", bg, { bg = it }, minLines = 4)
            IosField("故事目标", goal, { goal = it }, minLines = 2)
            IosField("开场白", opening, { opening = it }, minLines = 2)
            IosField("人物1身份", c1, { c1 = it }, minLines = 3)
            IosField("人物2身份", c2, { c2 = it }, minLines = 3)
            IosButton("AI 帮我补完", StudioPurple) {
                scope.launch {
                    busy = "AI 正在写剧本…"
                    try {
                        val prompt = aiScriptPrompt(name, bg, goal, opening, c1, c2)
                        val reply = AiClient.chat(prefs, prompt, listOf(AiClient.Msg("user", "请开始你的创作。")))
                        val cleaned = reply.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                        val o = JSONObject(cleaned)
                        if (name.isBlank()) name = o.optString("name", "")
                        if (bg.isBlank()) bg = o.optString("background", "")
                        if (goal.isBlank()) goal = o.optString("goal", "")
                        if (opening.isBlank()) opening = o.optString("openingRemark", "")
                        if (c1.isBlank()) c1 = o.optString("char1", "")
                        if (c2.isBlank()) c2 = o.optString("char2", "")
                        info = "剧本已由 AI 填好"
                    } catch (e: Exception) {
                        info = "生成失败：${e.message}"
                    }
                    busy = null
                }
            }
            if (id != null) {
                IosButton("导出这个剧本", StudioPurple, filled = false) {
                    val s = current()
                    val root = JSONObject().apply {
                        put("type", "EPhone_Studio_Script")
                        put("version", 1)
                        put("data", Backup.scriptToJson(s))
                    }
                    pendingExport = root.toString(2)
                    exportName = "[剧本]${s.name}.json"
                    exporter.launch(exportName)
                }
                IosButton("删除剧本", Ios.c.red, filled = false) { confirmDelete = true }
            }
        }
    }

    busy?.let { IosLoading(it) }
    info?.let { IosDialog("提示", it, "好", { info = null }, onDismiss = { info = null }) }
    if (saved) IosDialog("已保存", null, "好", { saved = false; onBack() })
    if (confirmDelete) {
        IosDialog(
            title = "确认删除",
            message = "确定要永久删除《${name.ifBlank { "这个剧本" }}》吗？",
            confirmText = "删除",
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    db.studio().deleteScript(current())
                    onBack()
                }
            },
            dismissText = "取消",
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StudioHistoryScreen(db: AppDb, onBack: () -> Unit) {
    val records by db.studio().histories().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var viewing by remember { mutableStateOf<StudioHistory?>(null) }
    var deleting by remember { mutableStateOf<StudioHistory?>(null) }
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    Column(Modifier.fillMaxSize().background(Ios.c.bg)) {
        IosTopBar("故事记录", onBack)
        if (records.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                T("还没有完成过任何故事", color = Ios.c.secondary)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(records, key = { it.id }) { r ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Ios.c.card)
                            .combinedClickable(onClick = { viewing = r }, onLongClick = { deleting = r })
                            .padding(16.dp),
                    ) {
                        T(r.scriptName, weight = FontWeight.SemiBold, maxLines = 1)
                        Spacer(Modifier.height(6.dp))
                        T("🎭 ${r.role1}、${r.role2}", size = 14, color = Ios.c.secondary, maxLines = 1)
                        Spacer(Modifier.height(4.dp))
                        T(fmt.format(Date(r.timestamp)), size = 13, color = Ios.c.secondary)
                    }
                }
            }
        }
    }

    viewing?.let { r ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { viewing = null }) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Ios.c.card).padding(20.dp),
            ) {
                T(r.scriptName, weight = FontWeight.SemiBold, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Column(Modifier.weight(1f, fill = false).height(420.dp).verticalScroll(rememberScrollState())) {
                    T(r.novelContent, size = 15)
                }
                Spacer(Modifier.height(12.dp))
                IosButton("关闭", StudioPurple) { viewing = null }
            }
        }
    }
    deleting?.let { r ->
        IosDialog(
            title = "删除记录",
            message = "确定要删除这条故事记录吗？",
            confirmText = "删除",
            onConfirm = {
                deleting = null
                scope.launch { db.studio().deleteHistory(r) }
            },
            dismissText = "取消",
            onDismiss = { deleting = null },
            destructive = true,
        )
    }
}

private fun aiScriptPrompt(name: String, bg: String, goal: String, opening: String, c1: String, c2: String): String {
    fun v(s: String) = s.trim().ifBlank { "(待生成)" }
    return """
# 你的角色
你是一位才华横溢、想象力丰富的剧本创作大师。

# 你的任务
根据下方【已有信息】，创作或补完一个引人入胜的戏剧剧本。在已有信息的基础上构思，并生成所有标记为【(待生成)】的空白部分。

# 已有信息
- 剧本名称: ${v(name)}
- 故事背景: ${v(bg)}
- 故事目标: ${v(goal)}
- 开场白: ${v(opening)}
- 人物1身份背景: ${v(c1)}
- 人物2身份背景: ${v(c2)}

# 输出要求（必须严格遵守）
1. 回复必须且只能是一个完整的严格JSON对象，不能有任何解释文字或Markdown标记。
2. JSON必须包含六个键: "name", "background", "goal", "openingRemark", "char1", "char2"。
3. 为所有标记为【(待生成)】的字段生成内容，并与已有信息保持一致、合乎逻辑。
4. 内容要有创造性和戏剧性，人物和背景要鲜明，包含动机和潜在的秘密。
5. 不能给人物1和人物2起名字，所有内容都不允许出现人物姓名，用身份指代。
6. 生成人物时重点写身份和背景，尽量不要包含人物性格。

现在，请开始你的创作。
""".trimIndent()
}
