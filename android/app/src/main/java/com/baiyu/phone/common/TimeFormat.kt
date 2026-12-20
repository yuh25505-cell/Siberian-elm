package com.baiyu.phone.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 列表右侧的时间：今天显示几点几分，昨天显示“昨天”，更早显示月/日。 */
fun formatListTime(millis: Long): String {
    val zone = ZoneId.systemDefault()
    val time = Instant.ofEpochMilli(millis).atZone(zone)
    val today = LocalDate.now(zone)
    val day = time.toLocalDate()
    return when (day) {
        today -> "%02d:%02d".format(time.hour, time.minute)
        today.minusDays(1) -> "昨天"
        else -> "${day.monthValue}/${day.dayOfMonth}"
    }
}
