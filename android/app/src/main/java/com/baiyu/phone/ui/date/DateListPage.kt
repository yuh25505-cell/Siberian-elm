package com.baiyu.phone.ui.date

import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.baiyu.phone.data.date.DateScene
import com.baiyu.phone.data.settings.ApiSettingsStore
import kotlin.math.abs

/** 场景的配图网址。自己填了图片链接或图片数据就直接用；否则按描述拼 AI 图，填了生图密钥走带密钥的接口。同一个场景每次拼出来一样；没有描述就返回空。 */
internal fun dateImageUrl(scene: DateScene?, suffix: String = ""): String {
    if (scene == null || scene.imagePrompt.isBlank()) return ""
    if (scene.imagePrompt.startsWith("http") || scene.imagePrompt.startsWith("data:image")) return scene.imagePrompt
    val prompt = Uri.encode(scene.imagePrompt + suffix)
    val seed = abs(scene.id.hashCode() % 100000)
    val query = "width=1024&height=640&nologo=true&model=flux&seed=$seed"
    val key = ApiSettingsStore.currentImageKey
    return if (key.isBlank()) "https://image.pollinations.ai/prompt/$prompt?$query"
    else "https://gen.pollinations.ai/image/$prompt?$query&key=${Uri.encode(key)}"
}

/** 网址原样交给图片组件；data:image 这种图片数据要先解出来。 */
@Composable
internal fun rememberDateImage(url: String): Any = remember(url) {
    if (url.startsWith("data:")) {
        runCatching { Base64.decode(url.substringAfter(","), Base64.DEFAULT) }.getOrDefault(ByteArray(0))
    } else {
        url
    }
}

/** 场景列表：两列海报卡片，AI配图（图没出来时是渐变色和大表情），点一下选人邀约，长按删除。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DateListPage(
    scenes: List<DateScene>,
    balance: Double,
    generating: Boolean,
    onPick: (DateScene) -> Unit,
    onDelete: (DateScene) -> Unit,
    onGenerate: () -> Unit,
    onCustom: () -> Unit,
    onHistory: () -> Unit,
) {
    var settings by remember { mutableStateOf(false) }
    if (settings) {
        DateSettingsPage { settings = false }
        return
    }
    val gen: Pair<String, () -> Unit> = if (generating) ("构思中…" to {}) else ("AI策划" to onGenerate)
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        DateHeader("约会大作战", right = listOf("记录" to onHistory, "自拟" to onCustom, gen))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
            Text(
                "钱包 ¥${"%.2f".format(balance)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f),
            )
            Text("设置", color = Rose, fontSize = 15.sp, modifier = Modifier.clickable { settings = true })
        }
        if (scenes.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(top = 60.dp), contentAlignment = Alignment.TopCenter) {
                Text("还没有约会场景，点右上角“AI策划”试试吧", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(scenes, key = { it.id }) { s ->
                    val (a, b) = sceneColors(s.name)
                    Box(
                        Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(22.dp))
                            .background(Brush.verticalGradient(listOf(a, b)))
                            .combinedClickable(onClick = { onPick(s) }, onLongClick = { onDelete(s) }),
                    ) {
                        Text(sceneEmoji(s.name), fontSize = 52.sp, modifier = Modifier.align(Alignment.TopCenter).padding(top = 22.dp))
                        val url = dateImageUrl(s)
                        if (url.isNotEmpty()) AsyncImage(rememberDateImage(url), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                        Column(
                            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))))
                                .padding(12.dp),
                        ) {
                            Text(s.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                            Text("¥${s.cost}", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
