package com.baiyu.phone.domain

import android.content.Context
import com.baiyu.phone.data.settings.LookStore
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 群聊后台实时活动：每个群自己开关、自己设间隔（秒）。
 * 存在 LookStore 的 picks 里，键是“groupbg:群编号”，会跟着导出/导入备份走；空着就是关闭。
 */
object GroupActivity {
    const val DEFAULT_SECONDS = 120
    const val MIN_SECONDS = 60
    private const val PREFIX = "groupbg:"

    fun key(cid: String) = "$PREFIX$cid"

    /** 这个群的活动间隔；没开返回 null。 */
    fun seconds(picks: Map<String, String>, cid: String): Int? =
        picks[key(cid)]?.toIntOrNull()?.coerceAtLeast(MIN_SECONDS)

    fun anyOn(ctx: Context): Boolean =
        LookStore.get(ctx).value.value.picks.any { it.key.startsWith(PREFIX) && it.value.isNotBlank() }

    /** 发给AI的后台提示，聊天里看不到。 */
    fun hint(): String {
        val now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("M月d日 HH:mm"))
        return "[系统提示：现在是$now，群里已经安静了一阵，用户不在线。请根据每个成员的人设，让成员之间自发聊一段自然、简短的对话，" +
            "可以闲聊、开个话题或接着之前的内容。不要对用户说话，不要拍用户，不要发起视频通话，不必每个成员都开口。]"
    }
}
