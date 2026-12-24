package com.baiyu.phone.ui.characters

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedSwitchRow
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val RULES = listOf("1" to "1天不聊熄灭", "3" to "3天不聊熄灭", "7" to "7天不聊熄灭", "-1" to "永不熄灭")

/** 一个聊天的火花设置，存成“开关,初始天数,熄灭天数,起算日期”。 */
private data class Spark(
    val on: Boolean = false,
    val initial: Int = 0,
    val limit: Int = 1,
    val since: LocalDate = LocalDate.now()
) {
    fun encode() = "$on,$initial,$limit,$since"

    companion object {
        fun decode(raw: String?): Spark = runCatching {
            val p = raw!!.split(",")
            Spark(p[0].toBoolean(), p[1].toInt(), p[2].toInt(), LocalDate.parse(p[3]))
        }.getOrDefault(Spark())
    }
}

/** 我发过消息的日子、今天和累计的消息条数（双方都算）。 */
private class Stats(val talked: Set<LocalDate>, val today: Int, val total: Int)

/** 续火花：天数按起算日之后我发消息的日子算。只在单聊显示。 */
@Composable
internal fun SparkRow(cid: String) {
    val context = LocalContext.current
    val app = context.applicationContext as BaiyuApp
    val store = remember { LookStore.get(context) }
    val looks by store.value.collectAsStateWithLifecycle()
    val spark = Spark.decode(looks.sparks[cid])
    var askDays by remember { mutableStateOf(false) }
    var askRule by remember { mutableStateOf(false) }
    var showIntimacy by remember { mutableStateOf(false) }
    val loaded by produceState<Stats?>(null, cid) {
        value = withContext(Dispatchers.IO) {
            val chat = app.characters.get(cid)
            if (chat == null || chat.isGroup) return@withContext null
            val zone = ZoneId.systemDefault()
            val now = LocalDate.now(zone)
            val said = app.db.messageDao().recentAll(cid, Int.MAX_VALUE)
                .filter { it.role == "user" || it.role == "assistant" }
                .map { it.role to Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() }
            Stats(
                said.filter { it.first == "user" }.map { it.second }.toSet(),
                said.count { it.second == now },
                said.size
            )
        }
    }
    val stats = loaded ?: return
    val count = streak(stats.talked, spark, LocalDate.now())

    fun save(s: Spark) = store.setSpark(cid, s.encode())

    GroupedList {
        GroupedSwitchRow("续火花系统", spark.on) {
            // 第一次打开时从今天起算
            save(if (looks.sparks[cid] == null) Spark(on = it) else spark.copy(on = it))
        }
        if (spark.on) {
            RowDivider()
            GroupedValueRow("火花", if (count == null) "已熄灭" else "🔥 $count 天") {}
            RowDivider()
            GroupedValueRow("初始天数", "${spark.initial}") { askDays = true }
            RowDivider()
            GroupedValueRow("熄灭规则", RULES.firstOrNull { it.first == "${spark.limit}" }?.second.orEmpty()) {
                askRule = true
            }
        }
        RowDivider()
        GroupedValueRow("亲密关系", "") { showIntimacy = true }
    }

    if (showIntimacy) {
        IntimacyPanel(cid, if (spark.on) count ?: 0 else 0, stats.today, stats.total) { showIntimacy = false }
    }

    if (askDays) {
        AppleInputDialog(
            title = "初始天数",
            initial = "${spark.initial}",
            confirmText = "保存",
            onConfirm = { v ->
                v.trim().toIntOrNull()?.takeIf { it >= 0 }?.let {
                    save(spark.copy(initial = it, since = LocalDate.now()))
                }
                askDays = false
            },
            onDismiss = { askDays = false }
        )
    }

    if (askRule) {
        AppleChoiceDialog(
            title = "熄灭规则",
            options = RULES,
            selected = setOf("${spark.limit}"),
            multi = false,
            emptyText = "",
            onConfirm = { picked ->
                picked.firstOrNull()?.toIntOrNull()?.let { save(spark.copy(limit = it)) }
                askRule = false
            },
            onDismiss = { askRule = false }
        )
    }
}

/** 聊天列表里角色名后面的火花和佩戴的徽章：没开火花、没佩戴就什么都不显示。 */
@Composable
internal fun SparkBadges(cid: String) {
    val context = LocalContext.current
    val app = context.applicationContext as BaiyuApp
    val looks by LookStore.get(context).value.collectAsStateWithLifecycle()
    val raw = looks.sparks[cid]
    val worn = looks.picks[LookStore.badgeKey(cid)].orEmpty()
    // 0 表示不显示，null 表示已熄灭
    val count by produceState<Int?>(0, cid, raw) {
        val spark = Spark.decode(raw)
        value = if (!spark.on) 0 else withContext(Dispatchers.IO) {
            val zone = ZoneId.systemDefault()
            val talked = app.db.messageDao().recentAll(cid, Int.MAX_VALUE)
                .filter { it.role == "user" }
                .map { Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() }
                .toSet()
            streak(talked, spark, LocalDate.now(zone))
        }
    }
    val days = count
    if (Spark.decode(raw).on) {
        if (days == null) {
            Text("🧊", fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp))
        } else if (days > 0) {
            Text(
                "🔥$days",
                fontSize = 13.sp,
                color = Color(0xFFFF6F00),
                modifier = Modifier.padding(start = 6.dp)
            )
        }
    }
    if (worn.isNotBlank()) {
        AsyncImage(worn, null, Modifier.padding(start = 4.dp).size(16.dp))
    }
}

/** 返回 null 表示已熄灭。中间整天没聊的天数达到熄灭天数，就从头数。 */
private fun streak(talked: Set<LocalDate>, spark: Spark, today: LocalDate): Int? {
    var count = spark.initial
    var last = spark.since.minusDays(1)
    fun broken(day: LocalDate) = spark.limit > 0 && ChronoUnit.DAYS.between(last, day) - 1 >= spark.limit
    talked.filter { it >= spark.since && it <= today }.sorted().forEach {
        if (broken(it)) count = 0
        count++
        last = it
    }
    return if (count > 0 && broken(today)) null else count
}
