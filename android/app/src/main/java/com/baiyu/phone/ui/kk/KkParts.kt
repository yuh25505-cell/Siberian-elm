package com.baiyu.phone.ui.kk

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialogFrame

/** kk查岗的主色：门牌粉。底色和文字跟随系统主题。 */
internal val KkPink = Color(0xFFFF6F91)

/** 胶囊按钮。 */
@Composable
internal fun KkPill(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        text,
        color = KkPink,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(KkPink.copy(alpha = 0.16f))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/** 页面顶部：大标题，左边可选返回，右边几个胶囊按钮。 */
@Composable
internal fun KkHeader(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (onBack != null) KkPill("‹", onClick = onBack)
        Text(
            title,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

/** 居中弹窗：标题加一段可以滚动的内容，下面“关闭 / 分享给Ta”。 */
@Composable
internal fun KkFindDialog(find: KkFind, onShare: () -> Unit, onDismiss: () -> Unit) {
    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(
            AppleAction("关闭") { onDismiss() },
            AppleAction("分享给Ta", AppleAction.Style.Bold) { onShare() },
        ),
    ) {
        Text(find.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Column(Modifier.padding(top = 8.dp).heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
            Text(find.content, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}
