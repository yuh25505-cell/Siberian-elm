package com.baiyu.phone.domain

import android.content.Context
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.settings.LookStore
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/** 告诉角色火花状态。设置格式和天数算法要跟 ui/characters/SparkRow.kt 保持一致。 */
object SparkPrompt {
    fun of(ctx: Context, cid: String): String = runCatching {
        val p = LookStore.get(ctx).value.value.sparks[cid]?.split(",") ?: return ""
        if (!p[0].toBoolean()) return ""
        val limit = p[2].toInt()
        val since = LocalDate.parse(p[3])
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val talked = runBlocking(Dispatchers.IO) {
            (ctx.applicationContext as BaiyuApp).db.messageDao().recentAll(cid, Int.MAX_VALUE)
                .filter { it.role == "user" }
                .map { Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() }
        }
        var count = p[1].toInt()
        var last = since.minusDays(1)
        fun broken(day: LocalDate) = limit > 0 && ChronoUnit.DAYS.between(last, day) - 1 >= limit
        talked.filter { it >= since && it <= today }.distinct().sorted().forEach {
            if (broken(it)) count = 0
            count++
            last = it
        }
        val status = when {
            count > 0 && broken(today) -> "你们的聊天火花【已熄灭】。之前曾连续聊了 $count 天，但现在中断了。"
            count > 10 -> "你们的聊天火花正在热烈燃烧，已经持续了【$count】天了！这是一个值得纪念的数字。"
            count > 0 -> "你们的聊天火花正在延续，已经持续了【$count】天。"
            else -> "你们刚刚点燃了聊天火花，要继续保持哦！"
        }
        "\n- **聊天火花状态**: $status\n"
    }.getOrDefault("")
}
