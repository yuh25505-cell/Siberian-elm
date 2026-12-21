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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baiyu.phone.ui.components.Avatar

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
    val (c1, c2) = ratingColors(ratingType)
    val bg = if (back) Modifier.background(MaterialTheme.colorScheme.surface) else Modifier.background(Brush.verticalGradient(listOf(c1, c2)))
    Dialog(
        onDismissRequest = onClose,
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
                if (onShare != null) DateButton("分享给Ta并结束", filled = false, onClick = onShare)
                DateButton(if (onShare != null) "不分享，结束" else "关闭", filled = false, onClick = onClose)
            }
        }
    }
}
