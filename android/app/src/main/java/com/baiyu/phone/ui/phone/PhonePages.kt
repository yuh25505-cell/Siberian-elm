@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.baiyu.phone.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.domain.phone.PhoneData
import com.baiyu.phone.domain.phone.PhoneSection
import com.baiyu.phone.domain.phone.objects
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ink @Composable get() = MaterialTheme.colorScheme.onSurface
private val gray @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val card @Composable get() = MaterialTheme.colorScheme.surface

/** 各个应用的内容页，每个有自己的排版。点一下打开，长按删除。 */
@Composable
internal fun PhoneList(
    s: PhoneSection,
    data: JSONObject,
    onOpen: (Int) -> Unit,
    onDelete: (Int) -> Unit,
) {
    val items = if (s == PhoneSection.BANK) data.optJSONObject("bank")?.optJSONArray("transactions").objects()
    else data.optJSONArray(s.key).objects()
    // 保留原来的序号，新的排在上面；轨迹按时间顺序
    val shown = items.withIndex().toList().let { if (s == PhoneSection.TRACK) it else it.reversed() }
    fun Modifier.press(i: Int) = combinedClickable(onClick = { onOpen(i) }, onLongClick = { onDelete(i) })

    if (s == PhoneSection.ALBUM) {
        LazyVerticalGrid(GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            itemsIndexed(shown) { _, (i, o) ->
                Box(Modifier.aspectRatio(1f).background(card).press(i).padding(8.dp), contentAlignment = Alignment.Center) {
                    Text(o.optString("hiddenContent"), color = gray, fontSize = 11.sp, maxLines = 5, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        return
    }
    val longest = if (s == PhoneSection.USAGE) items.maxOfOrNull { PhoneData.minutes(it.optString("duration")) } ?: 1 else 1
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (s == PhoneSection.BANK && data.has("bank")) item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF007AFF)).padding(22.dp)) {
                Text("余额", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                Text("¥%.2f".format(data.optJSONObject("bank")?.optDouble("balance", 0.0) ?: 0.0), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            }
        }
        itemsIndexed(shown) { _, (i, o) ->
            val box = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(card).press(i).padding(16.dp)
            when (s) {
                PhoneSection.CHATS -> Row(box, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF8E8E93)), contentAlignment = Alignment.Center) {
                        Text(o.optString("name").take(1), color = Color.White, fontSize = 19.sp)
                    }
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(o.optString("name"), color = ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text(o.optJSONArray("messages").objects().lastOrNull()?.optString("text").orEmpty(), color = gray, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                PhoneSection.MEMOS -> Column(box) {
                    Text(o.optString("title"), color = Color(0xFFD9A400), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(o.optString("content"), color = ink, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
                }
                PhoneSection.BANK -> Row(box, verticalAlignment = Alignment.CenterVertically) {
                    val income = o.optString("type") == "收入"
                    Text(o.optString("description"), color = ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text((if (income) "+" else "-") + "%.2f".format(o.optDouble("amount", 0.0)), color = if (income) Color(0xFF34C759) else ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
                PhoneSection.CART -> Row(box, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(o.optString("store"), color = gray, fontSize = 13.sp)
                        Text(o.optString("name"), color = ink, fontSize = 16.sp)
                    }
                    Text("¥%.2f".format(o.optDouble("price", 0.0)), color = Color(0xFFFF6A00), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                PhoneSection.BROWSER -> Column(box) {
                    Text("🔍 " + o.optString("query"), color = Color(0xFF007AFF), fontSize = 16.sp)
                    Text(o.optString("result"), color = gray, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
                }
                PhoneSection.TRACK -> Row(box) {
                    Box(Modifier.padding(top = 5.dp).size(10.dp).clip(CircleShape).background(Color(0xFFFF3B30)))
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(o.optString("time"), color = gray, fontSize = 13.sp)
                        Text(o.optString("location"), color = ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text(o.optString("activity"), color = ink, fontSize = 14.sp)
                    }
                }
                PhoneSection.USAGE -> Column(box) {
                    Row {
                        Text(o.optString("appName"), color = ink, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text(o.optString("duration"), color = gray, fontSize = 14.sp)
                    }
                    val part = (PhoneData.minutes(o.optString("duration")).toFloat() / longest.coerceAtLeast(1)).coerceIn(0.04f, 1f)
                    Box(Modifier.padding(top = 8.dp).fillMaxWidth(part).height(8.dp).clip(CircleShape).background(Color(0xFFAF52DE)))
                }
                PhoneSection.DIARY -> Column(box) {
                    Text(SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(o.optLong("timestamp"))), color = Color(0xFFA2845E), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(o.optString("content").replace(Regex("[*#>`]"), "").trim(), color = ink, fontSize = 16.sp, lineHeight = 26.sp, modifier = Modifier.padding(top = 8.dp))
                }
                PhoneSection.ALBUM -> Unit
            }
        }
    }
}

/** 一段聊天的内容。 */
@Composable
internal fun PhoneChat(chat: JSONObject, onDelete: (Int) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(chat.optJSONArray("messages").objects()) { i, m ->
            val me = m.optBoolean("me")
            Box(Modifier.fillMaxWidth(), contentAlignment = if (me) Alignment.CenterEnd else Alignment.CenterStart) {
                Text(
                    m.optString("text"),
                    color = if (me) Color.White else ink,
                    fontSize = 16.sp,
                    modifier = Modifier.widthIn(max = 280.dp).clip(RoundedCornerShape(18.dp))
                        .background(if (me) Color(0xFF007AFF) else card)
                        .combinedClickable(onClick = {}, onLongClick = { onDelete(i) })
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }
    }
}
