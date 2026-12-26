package com.baiyu.phone.ui.date

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.room.withTransaction
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.date.DateRecord
import com.baiyu.phone.data.date.DateStore
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** 把约会记录发进聊天：聊天里显示卡片，点开看全部，AI 能读到全文。 */
private suspend fun shareDateCard(app: BaiyuApp, r: DateRecord) {
    val story = r.story.joinToString("\n")
    val lines = JSONArray()
    r.story.forEach {
        val mine = it.startsWith("【你的选择】: ")
        val text = it.removePrefix("【你的选择】: ").removePrefix("【旁白】: ")
        lines.put(JSONObject().put("n", if (mine) "我" else "旁白").put("t", text).put("u", mine))
    }
    val card = JSONObject().put("head", r.rating).put("meta", r.sceneName)
        .put("content", "和${r.charName}的约会").put("foot", "约会记录").put("record", lines)
    val text = "[约会记录]\n约会场所: ${r.sceneName}\n约会评级: ${r.rating}\n--------------------\n$story"
    val now = System.currentTimeMillis()
    app.db.withTransaction {
        app.db.messageDao().save(
            MessageEntity(newId(), r.characterId, "user", text, MessageStatus.DONE, now, MessageType.KK_ITEM, card.toString())
        )
        app.db.characterDao().touch(r.characterId, "[约会记录]", now)
    }
}

/** 约会结算卡：正面是评级，点“翻看记录”看整场约会的文字。 */
@Composable
internal fun DateSummaryCard(
    avatar: String,
    charName: String,
    sceneName: String,
    rating: String,
    ratingType: String,
    story: List<String>,
    date: String,
    onShare: (() -> Unit)?,
    onClose: () -> Unit,
) {
    var back by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val (c1, c2) = ratingColors(ratingType)
    val bg = if (back) Modifier.background(MaterialTheme.colorScheme.surface) else Modifier.background(Brush.verticalGradient(listOf(c1, c2)))
    // 约会还没结束时（能分享的时候），关卡片前先问一句
    fun requestClose() {
        if (onShare != null) {
            closing = true
        } else {
            onClose()
        }
    }
    Dialog(
        onDismissRequest = { requestClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            Modifier.padding(24.dp).fillMaxWidth().heightIn(max = 560.dp)
                .clip(RoundedCornerShape(26.dp))
                .then(bg)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!back) {
                Avatar(avatar, charName, 84.dp)
                Text(rating, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
                Text("$charName · $sceneName", color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                Text(date, color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 22.dp))
            } else {
                Text("$charName · $sceneName", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Column(Modifier.weight(1f, fill = false).padding(vertical = 12.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        story.joinToString("\n\n"),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DateButton(if (back) "返回卡片" else "翻看记录", filled = !back) { back = !back }
                if (onShare != null) {
                    DateButton("分享给Ta并结束", filled = false) {
                        if (!sharing) {
                            sharing = true
                            val record = DateStore.get(app).value.value.records.firstOrNull {
                                it.charName == charName && it.sceneName == sceneName && it.story == story
                            }
                            if (record == null) {
                                onShare()
                            } else {
                                scope.launch {
                                    shareDateCard(app, record)
                                    onClose()
                                }
                            }
                        }
                    }
                }
                DateButton(if (onShare != null) "不分享，结束" else "关闭", filled = false, onClick = { requestClose() })
            }
        }
    }
    if (closing) {
        AppleDialog(
            title = "确认关闭",
            message = "确定要关闭结算卡片吗？关闭后约会即告结束。",
            actions = listOf(
                AppleAction("取消") { closing = false },
                AppleAction("关闭", AppleAction.Style.Destructive) {
                    closing = false
                    onClose()
                },
            ),
            onDismiss = { closing = false },
        )
    }
}
