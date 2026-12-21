package com.baiyu.phone.ui.studio

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.studio.StudioScript

/** 剧本列表：每个剧本是一张左边带琥珀色竖条的“票根”。点一下选角色开演，长按编辑。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StudioListPage(
    scripts: List<StudioScript>,
    onPlay: (StudioScript) -> Unit,
    onEdit: (StudioScript) -> Unit,
    onNew: () -> Unit,
    onImport: () -> Unit,
    onHistory: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        StudioHeader("lrq小剧场", right = listOf("记录" to onHistory, "导入" to onImport, "＋" to onNew))
        if (scripts.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(top = 60.dp), contentAlignment = Alignment.TopCenter) {
                Text("还没有剧本，点击右上角创建一个吧！", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(scripts, key = { it.id }) { s ->
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .combinedClickable(onClick = { onPlay(s) }, onLongClick = { onEdit(s) }),
                    ) {
                        Box(Modifier.width(8.dp).fillMaxHeight().background(Amber))
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                s.name.ifBlank { "未命名剧本" },
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "🎯 ${s.goal.ifBlank { "暂无目标" }}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
        }
    }
}
