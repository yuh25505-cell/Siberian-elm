package com.baiyu.phone.ui.lovers

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.lovers.LoversStore
import com.baiyu.phone.domain.lovers.LoversRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.AppleProgressDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

/** 每日足迹：对方一天的手机生活，按时间线排。今天的只显示到现在这个时刻。 */
@Composable
fun FootprintPage(c: CharacterEntity, store: LoversStore) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val spaces by store.spaces.collectAsStateWithLifecycle()
    val all = spaces[c.id]?.days.orEmpty()
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val runner = remember { LoversRunner(ChatClient()) }
    val today = LocalDate.now().toString()
    var day by rememberSaveable { mutableStateOf(today) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun generate() {
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) {
            message = "请先配置接口"
            return
        }
        busy = true
        scope.launch {
            try {
                val acts = runner.footprint(cfg, c)
                store.update(c.id) { it.copy(days = it.days + (today to acts)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "失败了：${e.message}"
            } finally {
                busy = false
            }
        }
    }

    val days = (all.keys + today).sortedDescending()
    val now = "%02d:%02d".format(LocalTime.now().hour, LocalTime.now().minute)
    val acts = all[day].orEmpty()
    val shown = if (day == today) acts.filter { it.time <= now } else acts

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        Text("足迹", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(days) { d ->
                Text(
                    if (d == today) "今天" else d.drop(5),
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    color = if (d == day) Color.White else colors.onSurface,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (d == day) LovePink else colors.surface)
                        .clickable { day = d }.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
        if (day == today && acts.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "生成今天的足迹", color = Color.White, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(LovePink)
                        .clickable { generate() }.padding(horizontal = 28.dp, vertical = 13.dp)
                )
            }
        } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 40.dp)) {
            items(shown) { a ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    Text(a.time, fontSize = 13.sp, color = colors.onSurfaceVariant, modifier = Modifier.width(48.dp).padding(top = 10.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxHeight()) {
                        Box(Modifier.size(38.dp).clip(CircleShape).background(colors.surface), contentAlignment = Alignment.Center) {
                            Text(a.icon, fontSize = 18.sp, maxLines = 1)
                        }
                        Box(Modifier.width(2.dp).weight(1f).background(LovePink.copy(alpha = 0.3f)))
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp, top = 8.dp, bottom = 18.dp)) {
                        Text(a.text, color = colors.onBackground)
                        if (a.duration.isNotBlank()) Text(a.duration, fontSize = 12.sp, color = colors.onSurfaceVariant)
                        if (a.skit.isNotBlank()) SkitCard(a.skit)
                    }
                }
            }
        }
    }

    if (busy) AppleProgressDialog("正在生成…")
    message?.let {
        AppleDialog(title = it, onDismiss = { message = null }, actions = listOf(AppleAction("好", AppleAction.Style.Bold) { message = null }))
    }
}

/** 小剧场卡片（电影票、小票等）：第一行是标题；带“|”的行左右分开。 */
@Composable
private fun SkitCard(skit: String) {
    val colors = MaterialTheme.colorScheme
    val lines = skit.split("\n")
    Column(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.surface)) {
        Text(
            lines.first(), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().background(LovePink).padding(horizontal = 12.dp, vertical = 8.dp),
        )
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            lines.drop(1).forEach { line ->
                val cut = line.lastIndexOf('|')
                Row(Modifier.fillMaxWidth()) {
                    Text(if (cut < 0) line else line.take(cut), color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    if (cut >= 0) Text(line.substring(cut + 1), color = colors.onSurface, fontSize = 14.sp, modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
    }
}
