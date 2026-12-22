package com.baiyu.phone.domain

import android.content.Context
import com.baiyu.phone.data.lovers.LoversStore
import com.baiyu.phone.data.memory.MemoryStore
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 单聊时额外带给AI的内容（约定、情侣空间），以及处理AI写日记、创建约定的指令。 */
object ChatExtras {
    private var app: Context? = null

    fun init(ctx: Context) {
        app = ctx.applicationContext
    }

    fun prompt(cid: String, name: String): String {
        val ctx = app ?: return ""
        val now = System.currentTimeMillis()
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
        return buildString {
            // 我建的约定所有角色都知道，角色建的只有它自己知道
            val plans = MemoryStore.get(ctx).items.value
                .filter { it.target > now && (it.author.isBlank() || it.author == name) }
                .sortedBy { it.target }
            if (plans.isEmpty()) {
                append("\n- **近期约定**: 目前没有特别的约定。\n")
            } else {
                append("\n# 近期约定与倒计时 (重要参考信息)\n")
                plans.forEach {
                    val diff = it.target - now
                    val days = diff / 86_400_000L
                    val hours = diff / 3_600_000L
                    val left = if (days > 1) "还有 $days 天" else if (hours > 0) "还有 $hours 小时" else "就是现在！"
                    append("- **${it.text}**: $left (目标: ${time.format(Date(it.target))})\n")
                }
            }

            val space = LoversStore.get(ctx).spaces.value[cid]
            if (space == null) {
                append("- **情侣空间**: 未开启\n")
            } else {
                append("\n# 情侣空间 (已开启，你记得里面发生过的事)\n")
                if (space.start.isNotBlank()) append("- 在一起的第一天: ${space.start}\n")
                space.letters.sortedByDescending { it.time }.take(3).forEach {
                    append("- ${if (it.mine) "用户" else "你"}写的情书: ${it.text.take(200)}\n")
                }
                space.moments.sortedByDescending { it.time }.take(3).forEach { m ->
                    append("- ${if (m.mine) "用户" else "你"}发的说说: ${m.text.take(200)}\n")
                    m.comments.takeLast(3).forEach {
                        append("  - ${if (it.mine) "用户" else "你"}评论: ${it.text.take(100)}\n")
                    }
                }
                space.questions.sortedByDescending { it.time }.take(3).forEach {
                    append("- 问答: 问「${it.text.take(100)}」答「${it.answer.take(100).ifBlank { "还没回答" }}」\n")
                }
                space.diaries.entries.sortedByDescending { it.key }.take(3).forEach { (day, d) ->
                    if (d.text.isNotBlank()) append("- $day 用户的日记(心情${d.mood}): ${d.text.take(200)}\n")
                    if (d.theirText.isNotBlank()) append("- $day 你的日记(心情${d.theirMood}): ${d.theirText.take(200)}\n")
                }
                space.focuses.sortedByDescending { it.time }.take(3).forEach {
                    val end = if (it.done) "完成了" else "中途结束"
                    append("- ${time.format(Date(it.time))} 一起专注「${it.task.take(50)}」${it.seconds / 60}分钟，$end\n")
                }
                space.photos.sortedByDescending { it.time }.take(3).forEach { p ->
                    append("- 相册照片: ${p.text.take(150)}\n")
                    p.comments.takeLast(2).forEach {
                        append("  - ${if (it.mine) "用户" else "你"}评论: ${it.text.take(100)}\n")
                    }
                }
            }

            append("\n**回忆与约定指令** (只在合适的时候用，放进 chatResponse 数组)\n")
            append("- **记录回忆**: `{\"type\": \"create_memory\", \"description\": \"用你的话记录下这个特殊瞬间。\"}`\n")
            append("- **创建约定/倒计时**: `{\"type\": \"create_countdown\", \"title\": \"约定的标题\", \"date\": \"YYYY-MM-DDTHH:mm:ss\"}`\n")
        }
    }

    /** 从AI原文里找出写日记、创建约定的指令并存下来，返回存了几条。 */
    fun apply(raw: String, name: String): Int {
        val ctx = app ?: return 0
        val items: List<JSONObject> = runCatching {
            val whole = JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1))
            val a = whole.getJSONArray("chatResponse")
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }
        }.getOrElse {
            Regex("\\{[^{}]*\\}").findAll(raw)
                .mapNotNull { m -> runCatching { JSONObject(m.value) }.getOrNull() }
                .toList()
        }
        val store = MemoryStore.get(ctx)
        var count = 0
        items.forEach { o ->
            when (o.optString("type")) {
                "create_memory" -> {
                    val text = o.optString("description").trim()
                    if (text.isNotEmpty()) {
                        store.add(text, author = name)
                        count++
                    }
                }
                "create_countdown" -> {
                    val title = o.optString("title").trim()
                    val at = runCatching {
                        SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.CHINA).parse(o.optString("date"))?.time
                    }.getOrNull()
                    if (title.isNotEmpty() && at != null && at > System.currentTimeMillis()) {
                        store.add(title, author = name, target = at)
                        count++
                    }
                }
            }
        }
        return count
    }
}
