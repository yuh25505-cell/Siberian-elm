package com.baiyu.phone.data.settings

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 报错记录：闪退和接口出错都记在一个小文件里，只留最近的一段。 */
object ErrorLog {
    private const val MAX = 20_000
    private var file: File? = null

    /** 应用启动时调一次，顺便接住闪退。 */
    fun install(ctx: Context) {
        file = File(ctx.filesDir, "error_log.txt")
        val next = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            add("闪退", e.stackTraceToString().take(4000))
            next?.uncaughtException(thread, e)
        }
    }

    @Synchronized
    fun add(source: String, message: String) {
        val f = file ?: return
        val time = SimpleDateFormat("M/d HH:mm:ss", Locale.CHINA).format(Date())
        val line = "[$time] $source\n${hideKeys(message)}\n----------\n"
        runCatching { f.writeText((read() + line).takeLast(MAX)) }
    }

    @Synchronized
    fun read(): String = runCatching { file?.takeIf { it.isFile }?.readText() }.getOrNull().orEmpty()

    /** 清空和导入备份时用。 */
    @Synchronized
    fun set(text: String) {
        runCatching { file?.writeText(text.takeLast(MAX)) }
    }

    private fun hideKeys(s: String) =
        s.replace(Regex("(key=|Bearer |sk-)[A-Za-z0-9_\\-]+"), "$1***")
}
