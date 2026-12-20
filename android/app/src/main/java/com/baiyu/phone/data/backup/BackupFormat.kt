package com.baiyu.phone.data.backup

import java.io.File

/**
 * 备份文件是一个压缩包，里面三样东西：
 * data.json（设置、角色、世界书、表情等）、messages.jsonl（消息，一行一条）、files/（头像和表情图片）。
 * 新做的功能有新数据时，要在 BackupCodec 里补上，并且在导出和导入里都带上。
 */
object BackupFormat {
    const val APP = "baiyu"
    const val VERSION = 1
    const val DATA = "data.json"
    const val MESSAGES = "messages.jsonl"
    const val FILES = "files/"
    const val FILE_MARK = "@file:"
    const val MESSAGE_BATCH = 500

    val FILE_NAME = Regex("[A-Za-z0-9_-]{1,64}")
}

/** 导出时给图片文件编号：同一个文件只放一份，数据里记成 @file:编号。 */
class FileRefs {
    private val byPath = LinkedHashMap<String, String>()
    val all: Map<String, String> get() = byPath

    fun ref(path: String): String {
        if (path.isBlank()) return ""
        if (path.startsWith("http")) return path
        if (!File(path).isFile) return ""
        return BackupFormat.FILE_MARK + byPath.getOrPut(path) { "f${byPath.size + 1}" }
    }
}
