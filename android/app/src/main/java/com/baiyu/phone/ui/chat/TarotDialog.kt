package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.WebAlert
import com.baiyu.phone.ui.components.WebField
import com.baiyu.phone.ui.components.WebFormButton
import com.baiyu.phone.ui.components.WebLabel
import com.baiyu.phone.ui.components.WebModalAction
import com.baiyu.phone.ui.components.isDarkLook
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class TarotCard(val name: String, val upright: String, val reversed: String)

/** 占卜历史存在 LookStore 里，跟着备份走。 */
private const val HISTORY = "tarot:history"

private val SPREADS = listOf(
    "单张牌 - 快速指引" to listOf("核心指引"),
    "三张牌 - 过去/现在/未来" to listOf("过去", "现在", "未来"),
    "三张牌 - 情境/挑战/建议" to listOf("情境", "挑战", "建议"),
    "凯尔特十字 - 深度分析" to listOf("现状", "挑战", "根基", "过去", "目标", "未来", "自我认知", "外部影响", "希望与恐惧", "最终结果"),
)

private val CARD = Regex("name:\\s*\"(.*?)\",\\s*upright:\\s*\"(.*?)\",\\s*reversed:\\s*\"(.*?)\"")

private fun masterPrompt(question: String, spread: String, details: String) = """
# 角色
你是一位世界级的塔罗牌解读大师，以深刻的洞察力、清晰的表达和富有同情心的指引而闻名。

# 核心任务
为用户提供一次全面、结构化且易于理解的塔罗牌解读。你的解读必须严格遵循下面的输出结构。

# 输出结构 (必须严格遵守)
你的回答必须包含以下三个部分，并使用Markdown加粗标题来分隔：

1.  **✨ 综合解读 (Overall Interpretation):**
首先，根据所有牌面的整体感觉，给出一个高度概括的、1-2句话的核心结论或氛围描述。

2.  **🃏 牌面详解 (Card Details):**
然后，逐一分析每一张牌。对于每一张牌，你必须：
-   使用格式 `**[牌位名称] - [牌名] ([正位/逆位])**` 作为小标题。
-   详细解释这张牌在这个特定牌位上，是如何回应用户的问题的。
-   将牌的象征意义与用户的具体情境（问题）紧密结合起来进行分析。

3.  **💡 核心建议 (Key Advice):**
最后，综合所有牌的信息，为用户提供一个明确、具体、可操作的行动建议或心态指引。

# 指导原则
- **故事性**: 将所有牌的含义编织成一个连贯的叙事，而不是简单地罗列关键词。
- **相关性**: 始终将解读直接与用户提出的具体问题联系起来。
- **清晰易懂**: 避免使用过于神秘或专业的术语。用平实的语言解释复杂的概念。
- **深度而非罗列**: 绝对不要只是重复我提供给你的“象征”关键词。你必须在这些关键词的基础上进行综合、提炼和深化，给出你作为大师的独特见解。

# 占卜信息
- **用户的问题**: "$question"
- **使用的牌阵**: $spread
- **抽到的牌及基础含义**:
$details

# 最终指令
你的最终输出【只能是】完整的、格式化后的解读文本。不要添加任何“好的，这是你的解读：”之类的对话性开场白。
"""

private fun readHistory(raw: String): List<JSONObject> = runCatching {
    val a = JSONArray(raw)
    (0 until a.length()).map { a.getJSONObject(it) }
}.getOrDefault(emptyList())

/** 塔罗占卜：写问题、选牌阵、抽牌，请“塔罗师”解读后发到当前聊天，角色再和我讨论。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TarotDialog(onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val deck = remember {
        runCatching {
            val text = app.assets.open("tarot.js").bufferedReader().use { it.readText() }
            CARD.findAll(text).map { TarotCard(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }.toList()
        }.getOrDefault(emptyList())
    }
    var question by remember { mutableStateOf("") }
    var spread by remember { mutableStateOf(0) }
    var picking by remember { mutableStateOf(false) }
    var allowReversed by remember { mutableStateOf(false) }
    var drawn by remember { mutableStateOf(emptyList<Pair<TarotCard, Boolean>>()) }
    var job by remember { mutableStateOf<Job?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var tip by remember { mutableStateOf<String?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<JSONObject?>(null) }
    val looks = remember { LookStore.get(app) }
    val look by looks.value.collectAsStateWithLifecycle()
    val history = readHistory(look.picks[HISTORY].orEmpty())

    fun saveHistory(list: List<JSONObject>) = looks.pick(HISTORY, JSONArray(list).toString())
    fun label(i: Int) = SPREADS[i].first + if (SPREADS[i].second.size == 10) " (10张牌)" else ""

    fun draw() {
        val count = SPREADS[spread].second.size
        when {
            question.isBlank() -> tip = "请输入您的问题或关注点。"
            deck.size < count -> tip = "牌组读取失败"
            else -> drawn = deck.shuffled().take(count).map { it to (allowReversed && Math.random() < 0.5) }
        }
    }

    fun send() {
        if (job != null) return
        val cid = AppState.openChatId ?: return
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) {
            error = "请先在API设置中配置好才能触发AI解读哦！"
            return
        }
        val asked = question.trim()
        val spreadName = SPREADS[spread].first
        val details = drawn.mapIndexed { i, (card, rev) ->
            "- ${SPREADS[spread].second[i]}: ${card.name} (${if (rev) "逆位" else "正位"})，象征: ${if (rev) card.reversed else card.upright}"
        }.joinToString("\n")
        job = scope.launch {
            try {
                val answer = ChatClient()
                    .complete(cfg, "", listOf("user" to masterPrompt(asked, spreadName, details))).trim()
                val now = System.currentTimeMillis()
                val shown = "🔮 塔罗牌解读 🔮\n\n您的问题：“$asked”\n\n${answer.replace("**", "")}"
                val hint = "[系统指令：刚刚系统为用户进行了一次塔罗牌占卜，解读结果是：“$answer”。现在，请你以角色的身份，和用户一起讨论这个结果。]"
                app.db.messageDao().save(
                    MessageEntity(newId(), cid, "user", shown, MessageStatus.DONE, now, MessageType.PAT, hint)
                )
                app.db.characterDao().touch(cid, "[塔罗占卜]", now)
                saveHistory(listOf(JSONObject().put("id", newId()).put("question", asked).put("time", now)) + history)
                onClose()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                job = null
                error = e.message ?: "网络出错"
            }
        }
    }

    val view = when {
        showHistory -> 2
        drawn.isNotEmpty() -> 1
        else -> 0
    }
    fun back() {
        if (view == 2) showHistory = false else drawn = emptyList()
    }

    Dialog(
        onDismissRequest = { if (view != 0) back() else if (job == null) onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        val colors = MaterialTheme.colorScheme
        val dark = isDarkLook()
        val soft = if (dark) Color(0xFF2C2C2E) else Color(0xFFF0F2F5)
        val height = (LocalConfiguration.current.screenHeightDp * 0.85f).dp
        Surface(
            modifier = Modifier.fillMaxWidth(0.95f).height(height),
            shape = RoundedCornerShape(15.dp),
            color = if (dark) Color(0xFF1C1C1E) else Color.White,
            contentColor = colors.onSurface
        ) {
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (view == 0) {
                        Text("塔罗牌占卜", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            WebModalAction("历史") { showHistory = true }
                            WebModalAction("关闭", onClose)
                        }
                    } else {
                        WebModalAction("返回") { back() }
                        Text(
                            if (view == 2) "占卜历史" else "占卜结果",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(15.dp)) {
                    when (view) {
                        0 -> {
                            WebLabel("您的问题或关注点")
                            WebField(question, { question = it }, "例如：我近期的桃花运如何？", lines = 2)
                            WebLabel("选择牌阵", Modifier.padding(top = 20.dp))
                            Box {
                                Text(
                                    label(spread),
                                    fontSize = 16.sp,
                                    modifier = Modifier.fillMaxWidth()
                                        .border(1.dp, colors.outlineVariant, RoundedCornerShape(8.dp))
                                        .clickable { picking = true }
                                        .padding(12.dp)
                                )
                                DropdownMenu(expanded = picking, onDismissRequest = { picking = false }) {
                                    SPREADS.indices.forEach { i ->
                                        DropdownMenuItem(
                                            text = { Text(label(i), fontSize = 15.sp) },
                                            onClick = { spread = i; picking = false }
                                        )
                                    }
                                }
                            }
                            WebLabel("牌面方向", Modifier.padding(top = 20.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                listOf(false to "仅正位", true to "包含逆位").forEach { (value, text) ->
                                    Row(
                                        Modifier.clickable { allowReversed = value },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(selected = allowReversed == value, onClick = { allowReversed = value })
                                        Text(text, fontSize = 16.sp)
                                    }
                                }
                            }
                            WebFormButton("洗牌并抽牌", modifier = Modifier.padding(top = 20.dp)) { draw() }
                        }
                        1 -> {
                            Text(
                                "您的问题是：“${question.trim()}”",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                                    .background(soft, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth().padding(top = 15.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                drawn.forEachIndexed { i, (card, rev) ->
                                    Column(
                                        Modifier.widthIn(min = 120.dp)
                                            .border(1.dp, colors.outlineVariant, RoundedCornerShape(8.dp))
                                            .padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            "[${SPREADS[spread].second[i]}]",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.primary,
                                            modifier = Modifier.padding(bottom = 4.dp)
                                        )
                                        Text("${card.name} ${if (rev) "(逆位)" else "(正位)"}", fontSize = 14.sp)
                                    }
                                }
                            }
                        }
                        else -> {
                            if (history.isEmpty()) {
                                Text(
                                    "还没有占卜历史哦",
                                    color = colors.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(top = 50.dp)
                                )
                            }
                            history.forEach { item ->
                                Box(
                                    Modifier.fillMaxWidth().padding(bottom = 12.dp)
                                        .background(
                                            if (dark) Color(0xFF2C2C2E) else Color(0xFFF9F9F9),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .border(1.dp, colors.outlineVariant, RoundedCornerShape(8.dp))
                                ) {
                                    Column(Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 36.dp)) {
                                        Text(
                                            item.optString("question"),
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(bottom = 8.dp)
                                        )
                                        Text(
                                            SimpleDateFormat("yyyy/M/d HH:mm:ss", Locale.CHINA)
                                                .format(Date(item.optLong("time"))),
                                            color = colors.onSurfaceVariant,
                                            fontSize = 13.sp
                                        )
                                    }
                                    Box(
                                        Modifier.align(Alignment.TopEnd).padding(5.dp).size(24.dp)
                                            .background(if (dark) Color(0xFF3E3E42) else Color(0xFFE0E0E0), CircleShape)
                                            .clickable { deleting = item },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("×", color = Color(0xFF888888), fontSize = 16.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                if (view == 1) {
                    HorizontalDivider(color = colors.outlineVariant)
                    Box(Modifier.padding(15.dp)) {
                        WebFormButton("发给塔罗师解读") { send() }
                    }
                }
            }
        }
        tip?.let { WebAlert(it) { tip = null } }
        if (job != null) {
            val cancel = {
                job?.cancel()
                job = null
            }
            AppleDialog(
                title = "正在解读…",
                actions = listOf(AppleAction("取消", AppleAction.Style.Bold) { cancel() }),
                onDismiss = {},
            )
        }
        error?.let {
            AppleDialog(
                title = "解读失败",
                message = it,
                actions = listOf(AppleAction("好", AppleAction.Style.Bold) { error = null }),
                onDismiss = { error = null },
            )
        }
        deleting?.let { item ->
            AppleDialog(
                title = "确定要删除这条占卜历史吗？",
                actions = listOf(
                    AppleAction("取消") { deleting = null },
                    AppleAction("删除", AppleAction.Style.Destructive) {
                        saveHistory(history.filter { it.optString("id") != item.optString("id") })
                        deleting = null
                    },
                ),
                onDismiss = { deleting = null },
            )
        }
    }
}
