package com.baiyu.phone.ui.characters

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedValueRow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 续火花：按聊天记录算我连续发过消息的天数，整整一天没聊就熄灭。只在单聊显示。 */
@Composable
internal fun SparkRow(cid: String) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val days by produceState<Int?>(null, cid) {
        value = withContext(Dispatchers.IO) {
            val chat = app.characters.get(cid)
            if (chat == null || chat.isGroup) return@withContext null
            val zone = ZoneId.systemDefault()
            val talked = app.db.messageDao().recentAll(cid, Int.MAX_VALUE)
                .filter { it.role == "user" }
                .map { Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() }
                .toSet()
            streak(talked, LocalDate.now(zone))
        }
    }
    days?.let { n ->
        GroupedList {
            GroupedValueRow("续火花", if (n > 0) "🔥 $n 天" else "未点亮") {}
        }
    }
}

/** 今天还没聊时从昨天往前数，火花还没灭。 */
private fun streak(talked: Set<LocalDate>, today: LocalDate): Int {
    var day = if (today in talked) today else today.minusDays(1)
    var count = 0
    while (day in talked) {
        count++
        day = day.minusDays(1)
    }
    return count
}
