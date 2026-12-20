package com.baiyu.phone.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.domain.reply.Poll
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialogFrame

/**
 * 发起投票：问题 + 至少 2 个选项，选项可以加、减（至少保留 2 个）。
 * 问题空的、有效选项不到 2 个的，调用 onInvalid 说明原因。
 */
@Composable
fun PollCreateDialog(
    onSend: (question: String, options: List<String>) -> Unit,
    onInvalid: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("取消", onClick = onDismiss),
            AppleAction("发起投票", AppleAction.Style.Bold) {
                val q = question.trim()
                val list = options.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                when {
                    q.isEmpty() -> onInvalid("请输入投票问题！")
                    list.size < 2 -> onInvalid("请至少输入2个有效的投票选项！")
                    else -> onSend(q, list)
                }
            }
        )
    ) {
        Column {
            Text(
                text = "发起投票",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            DialogField(question, { question = it }, "投票问题", KeyboardType.Text, Modifier.padding(top = 12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                options.forEachIndexed { i, text ->
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DialogField(
                            value = text,
                            onChange = { options[i] = it },
                            hint = "选项内容...",
                            type = KeyboardType.Text,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "−",
                            fontSize = 24.sp,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .clickable {
                                    if (options.size > 2) options.removeAt(i) else onInvalid("投票至少需要遄2个选项。")
                                }
                                .padding(start = 12.dp, end = 4.dp)
                        )
                    }
                }
            }
            Text(
                text = "＋ 添加选项",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 12.dp).clickable { options.add("") }
            )
        }
    }
}

/** 投票结果：问题、每个选项的票数和投票的人。 */
@Composable
fun PollResultDialog(poll: Poll, onDismiss: () -> Unit) {
    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(AppleAction("关闭", AppleAction.Style.Bold, onDismiss))
    ) {
        Column {
            Text(
                text = poll.question,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Column(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (poll.votes.isEmpty()) {
                    Text(
                        text = "还没有人投票。",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    poll.options.forEach { option ->
                        val voters = poll.votes[option].orEmpty()
                        Column(Modifier.padding(bottom = 12.dp)) {
                            Text(
                                text = "$option (${voters.size}票)",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (voters.isEmpty()) "无人投票" else voters.joinToString("、"),
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
