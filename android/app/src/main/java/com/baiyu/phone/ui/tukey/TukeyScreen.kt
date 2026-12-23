package com.baiyu.phone.ui.tukey

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp

private enum class Tab(val label: String, val glyph: String) {
    WALLET("钱包", "👛"),
    REPORTS("报表", "📊"),
    GROUP("群聊", "💬"),
    SETTINGS("设置", "⚙️")
}

/** 兔兔记账：底部四个页签（钱包 / 报表 / 记账群聊 / 设置），没有返回键，用系统左滑返回。 */
@Composable
fun TukeyScreen() {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val ts by app.tukey.value.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(Tab.GROUP) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                Tab.WALLET -> TukeyWalletTab(ts)
                Tab.REPORTS -> TukeyReportsTab(ts)
                Tab.GROUP -> TukeyGroupTab(ts)
                Tab.SETTINGS -> TukeySettingsTab(ts)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .navigationBarsPadding()
        ) {
            Tab.entries.forEach { t ->
                val on = tab == t
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { tab = t }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(t.glyph, fontSize = 22.sp)
                    Text(
                        text = t.label,
                        fontSize = 12.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (on) TukeyAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** 每个页签左上角的大标题。 */
@Composable
internal fun TukeyTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = 30.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(horizontal = 20.dp, vertical = 14.dp)
    )
}

/** 右下角的圆形“＋”按钮。 */
@Composable
internal fun TukeyFab(modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .padding(20.dp)
            .size(56.dp)
            .background(TukeyAccent, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text("＋", fontSize = 28.sp, color = Color.White)
    }
}

internal val TukeyCardShape = RoundedCornerShape(16.dp)
