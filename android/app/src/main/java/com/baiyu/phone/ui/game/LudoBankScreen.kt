package com.baiyu.phone.ui.game

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.game.LudoBank
import com.baiyu.phone.data.game.LudoBankStore
import com.baiyu.phone.data.game.LudoQuestion
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

private val Accent = Color(0xFFFF375F)

/** 飞行棋题库管理：题库列表 → 题目列表 → 编辑页。 */
@Composable
internal fun LudoBankScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val store = remember { LudoBankStore.get(context) }
    var banks by remember { mutableStateOf(store.load()) }
    var openId by remember { mutableStateOf<String?>(null) }
    var naming by remember { mutableStateOf(false) }
    /** 正在编辑第几题，-1 是新题，null 是没在编辑。 */
    var editing by remember { mutableStateOf<Int?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    /** 结果提示：标题和可选说明。 */
    var result by remember { mutableStateOf<Pair<String, String?>?>(null) }
    val open = banks.firstOrNull { it.id == openId }

    fun update(list: List<LudoBank>) {
        banks = list
        store.save(list)
    }

    fun replace(bank: LudoBank) = update(banks.map { if (it.id == bank.id) bank else it })

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            result = runCatching { LudoBankFile.read(context, uri, banks) }.fold(
                onSuccess = {
                    update(banks + it)
                    "导入成功" to "问题库“${it.name}”已成功导入，包含 ${it.questions.size} 个问题！"
                },
                onFailure = { "导入失败" to "无法解析文件，请确保它是正确的题库备份文件。\n\n错误: ${it.message ?: "未知错误"}" },
            )
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val bank = banks.firstOrNull { it.id == openId }
        if (uri != null && bank != null) {
            result = runCatching { LudoBankFile.write(context, uri, bank) }.fold(
                onSuccess = { "导出成功" to "问题库“${bank.name}”已成功导出！" },
                onFailure = { "导出失败" to "发生了一个错误: ${it.message ?: "未知错误"}" },
            )
        }
    }

    val index = editing
    if (naming) {
        Editor(
            title = if (open == null) "新题库" else "题库名称",
            initial = open?.name.orEmpty(),
            initialBoth = null,
            onCancel = { naming = false },
            onDelete = null,
        ) { text, _ ->
            if (open == null) update(banks + LudoBank(newId(), text, emptyList())) else replace(open.copy(name = text))
            naming = false
        }
    } else if (open != null && index != null) {
        val old = open.questions.getOrNull(index)
        Editor(
            title = if (old == null) "新题目" else "编辑题目",
            initial = old?.text.orEmpty(),
            initialBoth = old?.both ?: true,
            onCancel = { editing = null },
            onDelete = if (old == null) null else {
                { removing = true }
            },
            onBlank = { result = "问题内容不能为空！" to null },
        ) { text, both ->
            val question = LudoQuestion(text, both)
            val list = if (old == null) open.questions + question
            else open.questions.mapIndexed { i, q -> if (i == index) question else q }
            replace(open.copy(questions = list))
            editing = null
        }
    } else {
        BackHandler { if (open != null) openId = null else onClose() }
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Action(if (open == null) "完成" else "‹ 题库") { if (open != null) openId = null else onClose() }
                Row {
                    // 有的手机认不出 json 类型，所以这里不限制文件类型
                    if (open == null) Action("导入") { importer.launch(arrayOf("*/*")) }
                    Action("＋") { if (open == null) naming = true else editing = -1 }
                }
            }
            Text(
                open?.name ?: "题库",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (open == null) {
                    itemsIndexed(banks) { _, bank -> Line(bank.name, "${bank.questions.size} 题 ›") { openId = bank.id } }
                } else {
                    itemsIndexed(open.questions) { i, q -> Line(q.text, if (q.both) "都答" else "评价") { editing = i } }
                }
            }
            if (open != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Action("重命名") { naming = true }
                    Action("导出") { exporter.launch(LudoBankFile.fileName(open)) }
                    Action("删除题库") { deleting = true }
                }
            }
        }
    }

    if (removing && open != null && index != null) {
        AppleDialog(
            title = "删除问题",
            message = "确定要删除这个问题吗？",
            actions = listOf(
                AppleAction("取消") { removing = false },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    removing = false
                    editing = null
                    replace(open.copy(questions = open.questions.filterIndexed { i, _ -> i != index }))
                },
            ),
            onDismiss = { removing = false },
        )
    }

    if (deleting && open != null) {
        AppleDialog(
            title = "确认删除",
            message = "确定要删除问题库“${open.name}”吗？这将同时删除库内所有问题。",
            actions = listOf(
                AppleAction("取消") { deleting = false },
                AppleAction("删除", AppleAction.Style.Destructive) {
                    deleting = false
                    openId = null
                    update(banks.filter { it.id != open.id })
                },
            ),
            onDismiss = { deleting = false },
        )
    }

    result?.let { (title, message) ->
        AppleDialog(
            title = title,
            message = message,
            actions = listOf(AppleAction("好") { result = null }),
            onDismiss = { result = null },
        )
    }
}

/** initialBoth 为 null 时只填文字，不显示玩法选项。 */
@Composable
private fun Editor(
    title: String,
    initial: String,
    initialBoth: Boolean?,
    onCancel: () -> Unit,
    onDelete: (() -> Unit)?,
    onBlank: () -> Unit = {},
    onSave: (String, Boolean) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    var both by remember { mutableStateOf(initialBoth ?: true) }
    BackHandler(onBack = onCancel)
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().imePadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Action("取消", onCancel)
            Text(
                title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).wrapContentWidth(),
            )
            Action("存储") { if (text.isNotBlank()) onSave(text.trim(), both) else onBlank() }
        }
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp),
            cursorBrush = SolidColor(Accent),
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface).padding(16.dp),
        )
        if (initialBoth != null) {
            Row(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface).padding(3.dp),
            ) {
                listOf(true to "都回答", false to "一人答一人评").forEach { (value, label) ->
                    Text(
                        label,
                        color = if (both == value) Color.White else MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                            .background(if (both == value) Accent else Color.Transparent)
                            .clickable { both = value }.padding(vertical = 8.dp).wrapContentWidth(),
                    )
                }
            }
        }
        if (onDelete != null) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Action("删除题目", onDelete) }
        }
    }
}

@Composable
private fun Action(text: String, onClick: () -> Unit) {
    Text(text, color = Accent, fontSize = 17.sp, modifier = Modifier.clickable(onClick = onClick).padding(12.dp))
}

@Composable
private fun Line(title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
    }
}
