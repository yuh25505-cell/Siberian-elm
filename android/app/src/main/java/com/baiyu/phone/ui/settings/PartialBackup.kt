package com.baiyu.phone.ui.settings

import android.net.Uri
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.backup.BackupExporter
import com.baiyu.phone.data.backup.BackupFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** top：data.json 最外层的项；keys：settings 里的项。没列出来的设置项都归“设置和其他”。 */
class BackupPart(val id: String, val name: String, val top: List<String>, val keys: List<String>)

val BACKUP_PARTS = listOf(
    BackupPart(
        "chars", "角色和聊天", listOf("characters", "callRecords"),
        listOf("looks", "couple", "pets", "relations", "chatLook", "checkpoints", "lovers")
    ),
    BackupPart("books", "世界书", listOf("worldBookCategories", "worldBooks"), emptyList()),
    BackupPart("stickers", "表情", listOf("stickerCategories", "stickers"), emptyList()),
    BackupPart("social", "动态、微博、论坛", emptyList(), listOf("space", "weibo", "forum")),
    BackupPart("money", "钱包、记账、桃宝", emptyList(), listOf("walletBalance", "tukey", "taobao")),
    BackupPart("play", "约会和游戏", emptyList(), listOf("date", "kk", "ludoBanks", "studio", "aurora")),
    BackupPart("other", "设置和其他", emptyList(), emptyList())
)

/** 只含一部分内容的文件用另一个记号，免得被普通的“导入备份”当成整份覆盖。 */
private const val PART_APP = "baiyu-part"
private val FILE_REF = Regex("@file:([A-Za-z0-9_-]+)")

private class Unpacked(val data: JSONObject, val messages: File, val files: File)

private fun partOf(key: String) = BACKUP_PARTS.firstOrNull { key in it.keys }?.id ?: "other"

private fun workDir(app: BaiyuApp) = File(app.cacheDir, "parts").also {
    it.deleteRecursively()
    it.mkdirs()
}

private fun unpack(app: BaiyuApp, source: Uri, dir: File): Unpacked {
    val files = File(dir, "files").also { it.mkdirs() }
    val messages = File(dir, BackupFormat.MESSAGES)
    var data: String? = null
    val input = app.contentResolver.openInputStream(source) ?: error("打不开这个文件")
    ZipInputStream(BufferedInputStream(input)).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            val name = entry.name
            if (name == BackupFormat.DATA) {
                data = String(zip.readBytes())
            } else if (name == BackupFormat.MESSAGES) {
                messages.outputStream().use { zip.copyTo(it) }
            } else if (name.startsWith(BackupFormat.FILES)) {
                val short = name.removePrefix(BackupFormat.FILES)
                if (BackupFormat.FILE_NAME.matches(short)) {
                    File(files, short).outputStream().use { zip.copyTo(it) }
                }
            }
        }
    }
    val json = runCatching { JSONObject(data.orEmpty()) }.getOrNull()
    if (json == null || json.optString("app") !in listOf(BackupFormat.APP, PART_APP)) error("这不是白榆的备份文件")
    if (json.optInt("format", 1) > BackupFormat.VERSION) error("请先把应用更新到最新")
    if (!messages.exists()) messages.writeText("")
    return Unpacked(json, messages, files)
}

private fun pack(app: BaiyuApp, target: Uri, data: JSONObject, messages: File, files: Map<String, File>) {
    val used = HashSet<String>()
    val text = data.toString()
    FILE_REF.findAll(text).forEach { used.add(it.groupValues[1]) }
    messages.forEachLine { line -> FILE_REF.findAll(line).forEach { used.add(it.groupValues[1]) } }
    val out = app.contentResolver.openOutputStream(target, "w") ?: error("没法写入你选的位置")
    ZipOutputStream(BufferedOutputStream(out)).use { zip ->
        zip.putNextEntry(ZipEntry(BackupFormat.DATA))
        zip.write(text.toByteArray())
        zip.closeEntry()
        zip.putNextEntry(ZipEntry(BackupFormat.MESSAGES))
        messages.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
        files.forEach { (name, f) ->
            if (name in used && f.isFile) {
                zip.putNextEntry(ZipEntry(BackupFormat.FILES + name))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }
}

/** 先按平常的方式导出一份现在的全部内容。 */
private suspend fun current(app: BaiyuApp, dir: File): Unpacked {
    val zip = File(dir, "current.zip")
    BackupExporter(
        app, app.db, app.apiSettings, app.themeSettings, app.wallet,
        app.desktop, app.fonts, app.tukey, app.weibo
    ).export(Uri.fromFile(zip))
    return unpack(app, Uri.fromFile(zip), File(dir, "current"))
}

suspend fun exportParts(app: BaiyuApp, ids: Set<String>, target: Uri) = withContext(Dispatchers.IO) {
    val dir = workDir(app)
    try {
        val all = current(app, dir)
        val settings = JSONObject()
        val source = all.data.getJSONObject("settings")
        source.keys().forEach { if (partOf(it) in ids) settings.put(it, source.get(it)) }
        val out = JSONObject().put("app", PART_APP).put("format", BackupFormat.VERSION)
            .put("createdAt", System.currentTimeMillis())
            .put("parts", JSONArray(ids.toList())).put("settings", settings)
        BACKUP_PARTS.filter { it.id in ids }.flatMap { it.top }.forEach { out.put(it, all.data.opt(it)) }
        val messages = if ("chars" in ids) all.messages else File(dir, "empty").also { it.writeText("") }
        pack(app, target, out, messages, all.files.listFiles().orEmpty().associateBy { it.name })
    } finally {
        dir.deleteRecursively()
    }
}

/** 这个文件里有哪些项目可以导入。 */
suspend fun partsIn(app: BaiyuApp, source: Uri): List<String> = withContext(Dispatchers.IO) {
    val dir = workDir(app)
    try {
        val parts = unpack(app, source, dir).data.optJSONArray("parts")
        if (parts == null) BACKUP_PARTS.map { it.id } else List(parts.length()) { parts.getString(it) }
    } finally {
        dir.deleteRecursively()
    }
}

/** 把选中的项目换成文件里的，其余保持现状，合成一份完整备份返回。 */
suspend fun mergeParts(app: BaiyuApp, ids: Set<String>, source: Uri): Uri = withContext(Dispatchers.IO) {
    val dir = workDir(app)
    val now = current(app, dir)
    val new = unpack(app, source, File(dir, "incoming"))

    // 两份文件里的图片编号会重名，给导入的加前缀
    fun rename(s: String) = s.replace(BackupFormat.FILE_MARK, BackupFormat.FILE_MARK + "imp_")
    fun renamed(v: Any): Any = when (v) {
        is JSONObject -> JSONObject(rename(v.toString()))
        is JSONArray -> JSONArray(rename(v.toString()))
        is String -> rename(v)
        else -> v
    }
    fun take(from: JSONObject, to: JSONObject, key: String) {
        val v = from.opt(key)
        if (v == null) to.remove(key) else to.put(key, renamed(v))
    }

    BACKUP_PARTS.filter { it.id in ids }.flatMap { it.top }.forEach { take(new.data, now.data, it) }
    val mine = now.data.getJSONObject("settings")
    val theirs = new.data.optJSONObject("settings") ?: JSONObject()
    val keys = (mine.keys().asSequence() + theirs.keys().asSequence()).toSet()
    keys.filter { partOf(it) in ids }.forEach { take(theirs, mine, it) }

    val messages = if ("chars" in ids) {
        File(dir, "messages").also { f ->
            f.bufferedWriter().use { w -> new.messages.forEachLine { w.write(rename(it) + "\n") } }
        }
    } else {
        now.messages
    }
    val files = now.files.listFiles().orEmpty().associateBy { it.name } +
        new.files.listFiles().orEmpty().associateBy { "imp_" + it.name }
    val merged = File(dir, "merged.zip")
    pack(app, Uri.fromFile(merged), now.data, messages, files)
    Uri.fromFile(merged)
}
