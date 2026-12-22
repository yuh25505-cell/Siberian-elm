package com.baiyu.phone.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.settings.Relation

/** 不是好友时，输入框换成这一块。 */
@Composable
fun RelationPanel(
    relation: Relation,
    name: String,
    onUnblock: () -> Unit,
    onForceApply: () -> Unit,
    onApply: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val text = when (relation.status) {
            Relation.BLOCKED_BY_USER -> "你已将“$name”拉黑。"
            Relation.BLOCKED_BY_AI -> "你被对方拉黑了。"
            Relation.PENDING_USER -> "“$name”请求添加你为好友：\n“${relation.reason}”"
            Relation.PENDING_AI -> "好友申请已发送，等待对方通过..."
            else -> "“$name”正在写好友申请..."
        }
        Text(
            text,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        when (relation.status) {
            Relation.BLOCKED_BY_USER -> {
                PanelButton("解除拉黑", true, onUnblock)
                PanelButton("让对方现在申请好友", false, onForceApply)
            }
            Relation.BLOCKED_BY_AI -> PanelButton("重新申请加为好友", true, onApply)
            Relation.PENDING_USER -> {
                PanelButton("接受", true, onAccept)
                PanelButton("拒绝", false, onReject)
            }
        }
    }
}

@Composable
private fun PanelButton(text: String, filled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (filled) Color.White else MaterialTheme.colorScheme.primary
        )
    }
}
