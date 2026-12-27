package com.baiyu.phone.ui.chat

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.domain.reply.Poll
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialogFrame
import com.baiyu.phone.ui.components.WebField
import com.baiyu.phone.ui.components.WebFormButton
import com.baiyu.phone.ui.components.WebLabel
import com.baiyu.phone.ui.components.WebModal
import com.baiyu.phone.ui.components.WebModalButton
import com.baiyu.phone.ui.components.WebRemoveButton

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
    WebModal(
        title = "发起投票",
        onDismiss = onDismiss,
        footer = {
            WebModalButton("取消", false, Modifier.weight(1f), onDismiss)
            WebModalButton("发起投票", true, Modifier.weight(1f)) {
                val q = question.trim()
                val list = options.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                when {
                    q.isEmpty() -> onInvalid("请输入投票问题！")
                    list.size < 2 -> onInvalid("请至少输入2个有效的投票选项！")
                    else -> onSend(q, list)
                }
            }
        }
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(15.dp)) {
            WebLabel("投票问题")
            WebField(question, { question = it }, "例如：今晚我们看什么电影？", lines = 2)
            WebLabel("投票选项 (至少2项)", Modifier.padding(top = 20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEachIndexed { i, text ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WebField(text, { options[i] = it }, "选项内容...", Modifier.weight(1f))
                        WebRemoveButton {
                            if (options.size > 2) options.removeAt(i) else onInvalid("投票至少需要2个选项。")
                        }
                    }
                }
            }
            WebFormButton("+ 添加选项", secondary = true, modifier = Modifier.padding(top = 12.dp)) {
                options.add("")
            }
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
