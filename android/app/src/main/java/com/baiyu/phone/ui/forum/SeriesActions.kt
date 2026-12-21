package com.baiyu.phone.ui.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.forum.ForumStore
import com.baiyu.phone.domain.forum.FanficRunner
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val seriesScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

/** 正在写下一章的连载编号，没有就是 null。书架和帖子页共用。 */
internal var seriesBusyId by mutableStateOf<String?>(null)

/** 续写下一章（追更）。出错通过 onError 交给界面弹窗。 */
internal fun writeNextChapter(app: BaiyuApp, seriesId: String, onError: (String) -> Unit) {
    if (!app.apiSettings.config.value.ready) {
        onError("请先配置接口")
        return
    }
    if (seriesBusyId != null) {
        onError("上一章还在生成中，请稍等")
        return
    }
    seriesBusyId = seriesId
    seriesScope.launch {
        try {
            FanficRunner(ForumStore.get(app), ChatClient()).nextChapter(seriesId, app.apiSettings.config.value)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError(e.message ?: "追更失败")
        } finally {
            seriesBusyId = null
        }
    }
}

/** 连载相关的小按钮，enabled 为假时变灰不能点。 */
@Composable
internal fun MiniButton(label: String, primary: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val fill = if (primary && enabled) Green else Green.copy(alpha = 0.15f)
    val text = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        primary -> Color.White
        else -> Green
    }
    Text(
        label,
        color = text,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (enabled) fill else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(enabled = enabled) { onClick() }.padding(horizontal = 14.dp, vertical = 6.dp),
    )
}
