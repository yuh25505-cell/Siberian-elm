package com.baiyu.phone.ui.aurora

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import okhttp3.OkHttpClient
import okhttp3.Request
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

internal enum class AuroraMode(val label: String) { VIDEO("看视频"), TEXT("读小说"), CUSTOM("自定义") }

/** 这一次漫游放的是什么。 */
internal data class AuroraShow(
    val mode: AuroraMode,
    val title: String,
    val media: Uri? = null,
    val image: Uri? = null,
    val subtitle: Uri? = null,
    val subtitleUrl: String = "",
    val text: Uri? = null,
    val textUrl: String = "",
    val bookId: String? = null,
    val key: Long = System.nanoTime()
)

/** 正在进行的漫游。line 是当前台词，segment 是当前读到的那一段。 */
internal object AuroraSession {
    var show by mutableStateOf<AuroraShow?>(null)
        private set

    @Volatile
    var line = ""

    @Volatile
    var segment = ""

    fun start(s: AuroraShow) {
        line = ""
        segment = ""
        show = s
    }

    fun close() {
        line = ""
        segment = ""
        show = null
    }

    /** 给角色看的情景，照网页版写法。没在漫游时是空的。 */
    fun context(): String {
        val s = show ?: return ""
        if (s.mode == AuroraMode.TEXT) {
            val part = segment.ifBlank { "（用户刚刚开始阅读，暂无具体片段）" }
            return "\n# 【特殊情景：正在一起读小说】\n你和用户正在一起阅读《${s.title}》。\n" +
                "**当前页面显示的内容片段如下**：\n“...$part...”\n" +
                "**任务**：请仔细阅读上述片段。你的回复必须基于这段具体内容。例如：评价这段剧情、讨论人物的行为、或者感叹作者的文笔。\n"
        }
        val kind = if (s.mode == AuroraMode.VIDEO) "看视频" else "听音频/看图"
        val now = line
        return if (now.isNotBlank()) {
            "\n# 【特殊情景：正在一起$kind】\n你和用户此刻正在一起欣赏《${s.title}》。\n" +
                "**刚才听到的台词/字幕是**：“$now”\n" +
                "**任务**：请根据这句台词内容和氛围，以你当前角色的身份即时发表评论、吐槽、感叹或与用户讨论。假装你也正在听/看，反应要即时且自然。\n"
        } else {
            "\n# 【特殊情景：正在一起$kind】\n你和用户正在一起欣赏《${s.title}》。当前片段没有台词。你可以随意聊聊当下的氛围，或者问用户感觉如何。\n"
        }
    }
}

internal data class Cue(val start: Double, val end: Double, val text: String)

private val lrcTag = Regex("""\[(\d{1,2}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
private val srtTime = Regex("""((?:\d{1,2}:)?\d{1,2}:\d{1,2}[.,]\d{1,3})\s*-->\s*((?:\d{1,2}:)?\d{1,2}:\d{1,2}[.,]\d{1,3})""")

private fun seconds(t: String): Double =
    t.replace(',', '.').split(':').fold(0.0) { sum, p -> sum * 60 + (p.toDoubleOrNull() ?: 0.0) }

/** 支持 SRT、VTT、LRC。 */
internal fun parseCues(raw: String): List<Cue> {
    val data = raw.replace("\r\n", "\n").replace('\r', '\n').trim()
    if (!data.contains("-->")) {
        val rows = data.lines().mapNotNull { l ->
            val m = lrcTag.find(l) ?: return@mapNotNull null
            val (min, sec, frac) = m.destructured
            val time = min.toInt() * 60 + sec.toInt() + if (frac.isEmpty()) 0.0 else frac.padEnd(3, '0').toInt() / 1000.0
            val text = l.replace(lrcTag, "").trim()
            if (text.isEmpty()) null else time to text
        }.sortedBy { it.first }
        return rows.mapIndexed { i, r -> Cue(r.first, rows.getOrNull(i + 1)?.first ?: (r.first + 5), r.second) }
    }
    return data.split(Regex("\n\\s*\n")).mapNotNull { block ->
        val lines = block.lines()
        val at = lines.indexOfFirst { srtTime.containsMatchIn(it) }
        if (at < 0) return@mapNotNull null
        val m = srtTime.find(lines[at])!!
        val text = lines.drop(at + 1).joinToString("\n").trim()
        if (text.isEmpty()) null else Cue(seconds(m.groupValues[1]), seconds(m.groupValues[2]), text)
    }
}

/** 先按 UTF-8 读，读不通就按 GBK。 */
private fun decode(bytes: ByteArray): String = try {
    Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
} catch (e: Exception) {
    String(bytes, Charset.forName("GBK"))
}

/** 读本地文件或下载链接。要在后台线程调用。 */
internal fun readText(ctx: Context, uri: Uri?, url: String): String {
    val bytes = if (uri != null) {
        ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
    } else {
        OkHttpClient().newCall(Request.Builder().url(url).build()).execute().use {
            check(it.isSuccessful)
            it.body!!.bytes()
        }
    }
    return decode(bytes)
}
