package com.baiyu.phone.ui.settings

import android.net.Uri
import com.baiyu.phone.BaiyuApp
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

/** 单个角色的文件用单独的记号，免得被“导入备份”当成整份覆盖。 */
private const val ROLE_APP = "baiyu-role"

/** 设置里按角色存东西的几块；动态、微博、钱包这些公共内容不跟着单个角色走。 */
private val ROLE_KEYS = listOf(
    "looks", "couple", "pets", "relations", "chatLook", "checkpoints", "lovers", "kk", "date"
)
private val OWNER_FIELDS = listOf("chatId", "cid", "characterId", "charId", "ownerCid", "id")
private val ROLE_FILE_REF = Regex("@file:([A-Za-z0-9_-]+)")

private class RoleFile(val data: JSONObject, val messages: File, val files: File)

private fun roleDir(app: BaiyuApp) = File(app.cacheDir, "role").also {
    it.deleteRecursively()
    it.mkdirs()
}

private fun open(app: BaiyuApp, source: Uri, dir: File): RoleFile {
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
    val json = runCatching { JSONObject(data.orEmpty()) }.getOrNull() ?: error("这不是白榆的备份文件")
    if (json.optInt("format", 1) > BackupFormat.VERSION) error("请先把应用更新到最新")
    if (!messages.exists()) messages.writeText("")
    return RoleFile(json, messages, files)
}

/** 打包时只带文字里提到的图片。 */
private fun write(app: BaiyuApp, target: Uri, data: JSONObject, messages: File, files: Map<String, File>) {
    val used = HashSet<String>()
    val text = data.toString()
    ROLE_FILE_REF.findAll(text).forEach { used.add(it.groupValues[1]) }
    messages.forEachLine { line -> ROLE_FILE_REF.findAll(line).forEach { used.add(it.groupValues[1]) } }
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

/** 现在的全部内容。 */
private suspend fun everything(app: BaiyuApp, dir: File): RoleFile {
    val zip = File(dir, "all.zip")
    exportParts(app, BACKUP_PARTS.map { it.id }.toSet(), Uri.fromFile(zip))
    return open(app, Uri.fromFile(zip), File(dir, "all"))
}

private fun rows(o: JSONObject, key: String): List<JSONObject> {
    val a = o.optJSONArray(key) ?: return emptyList()
    return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
}

private fun belongs(key: String, cid: String) =
    key == cid || key.startsWith("$cid:") || key.endsWith(":$cid") || key.contains(":$cid:") || key.endsWith("_$cid")

private fun owned(v: Any, cid: String) =
    v == cid || (v is JSONObject && OWNER_FIELDS.any { v.opt(it) == cid })

/** 只留下和这个角色有关的内容；一点都没有就返回 null。 */
private fun only(v: Any?, cid: String): Any? = when (v) {
    is JSONObject -> {
        val out = JSONObject()
        v.keys().forEach { k ->
            val child = v.get(k)
            val kept = if (belongs(k, cid)) child else only(child, cid)
            if (kept != null) out.put(k, kept)
        }
        out.takeIf { it.length() > 0 }
    }
    is JSONArray -> {
        val out = JSONArray()
        for (i in 0 until v.length()) if (owned(v.get(i), cid)) out.put(v.get(i))
        out.takeIf { it.length() > 0 }
    }
    else -> null
}

/** mine 里属于这个角色的换成 theirs 里的，别人的原样不动。 */
private fun overlay(mine: Any?, theirs: Any?, cid: String): Any? = when {
    mine is JSONObject || (mine == null && theirs is JSONObject) -> {
        val m = (mine as JSONObject?) ?: JSONObject()
        val t = (theirs as? JSONObject) ?: JSONObject()
        val keys = m.keys().asSequence().toList() + t.keys().asSequence().toList()
        keys.distinct().forEach { k ->
            if (belongs(k, cid)) {
                if (t.has(k)) m.put(k, t.get(k)) else m.remove(k)
            } else {
                val next = overlay(m.opt(k), t.opt(k), cid)
                if (next != null) m.put(k, next)
            }
        }
        m
    }
    mine is JSONArray || (mine == null && theirs is JSONArray) -> {
        val out = JSONArray()
        (mine as? JSONArray)?.let { a -> for (i in 0 until a.length()) if (!owned(a.get(i), cid)) out.put(a.get(i)) }
        (theirs as? JSONArray)?.let { a -> for (i in 0 until a.length()) out.put(a.get(i)) }
        out
    }
    else -> mine
}

suspend fun exportRole(app: BaiyuApp, cid: String, target: Uri) = withContext(Dispatchers.IO) {
    val dir = roleDir(app)
    try {
        val all = everything(app, dir)
        val role = rows(all.data, "characters").firstOrNull { it.optString("id") == cid } ?: error("找不到这个角色")
        val bookIds = role.optString("linkedWorldBookIds").split(',').filter { it.isNotBlank() }
        val books = rows(all.data, "worldBooks").filter { it.optString("id") in bookIds }
        val bookCats = books.map { it.optString("categoryId") }
        val stickers = rows(all.data, "stickers").filter { it.optString("ownerCid") == cid }
        val stickerCats = stickers.map { it.optString("categoryId") }
        val source = all.data.getJSONObject("settings")
        val settings = JSONObject()
        ROLE_KEYS.forEach { key -> only(source.opt(key), cid)?.let { settings.put(key, it) } }
        val out = JSONObject().put("app", ROLE_APP).put("format", BackupFormat.VERSION)
            .put("createdAt", System.currentTimeMillis())
            .put("roleId", cid).put("roleName", role.optString("name"))
            .put("characters", JSONArray().put(role))
            .put("callRecords", JSONArray(rows(all.data, "callRecords").filter { it.optString("chatId") == cid }))
            .put("worldBooks", JSONArray(books))
            .put("worldBookCategories", JSONArray(rows(all.data, "worldBookCategories").filter { it.optString("id") in bookCats }))
            .put("stickers", JSONArray(stickers))
            .put("stickerCategories", JSONArray(rows(all.data, "stickerCategories").filter { it.optString("id") in stickerCats }))
            .put("settings", settings)
        val messages = File(dir, "role-messages")
        messages.bufferedWriter().use { w ->
            all.messages.forEachLine { line ->
                if (line.isNotBlank() && JSONObject(line).optString("characterId") == cid) w.write(line + "\n")
            }
        }
        write(app, target, out, messages, all.files.listFiles().orEmpty().associateBy { it.name })
    } finally {
        dir.deleteRecursively()
    }
}

/** 这个文件里是哪个角色。 */
suspend fun roleNameIn(app: BaiyuApp, source: Uri): String = withContext(Dispatchers.IO) {
    val dir = roleDir(app)
    try {
        val data = open(app, source, dir).data
        if (data.optString("app") != ROLE_APP) error("这不是单个角色的备份文件")
        data.optString("roleName")
    } finally {
        dir.deleteRecursively()
    }
}

/** 把文件里的角色换进现在的内容，合成一份完整备份返回。 */
suspend fun mergeRole(app: BaiyuApp, source: Uri): Uri = withContext(Dispatchers.IO) {
    val dir = roleDir(app)
    val now = everything(app, dir)
    val new = open(app, source, File(dir, "incoming"))
    if (new.data.optString("app") != ROLE_APP) error("这不是单个角色的备份文件")
    val cid = new.data.getString("roleId")

    // 两份文件里的图片编号会重名，给导入的加前缀
    fun rename(s: String) = s.replace(BackupFormat.FILE_MARK, BackupFormat.FILE_MARK + "imp_")
    val incoming = JSONObject(rename(new.data.toString()))

    fun replace(key: String, field: String) {
        val kept = rows(now.data, key).filter { it.optString(field) != cid }
        now.data.put(key, JSONArray(kept + rows(incoming, key)))
    }
    fun addMissing(key: String) {
        val mine = rows(now.data, key)
        val ids = mine.map { it.optString("id") }.toSet()
        now.data.put(key, JSONArray(mine + rows(incoming, key).filter { it.optString("id") !in ids }))
    }
    replace("characters", "id")
    replace("callRecords", "chatId")
    replace("stickers", "ownerCid")
    addMissing("stickerCategories")
    addMissing("worldBooks")
    addMissing("worldBookCategories")

    val mine = now.data.getJSONObject("settings")
    val theirs = incoming.optJSONObject("settings") ?: JSONObject()
    ROLE_KEYS.forEach { key -> overlay(mine.opt(key), theirs.opt(key), cid)?.let { mine.put(key, it) } }
    now.data.put("app", BackupFormat.APP)
    now.data.remove("parts")

    val messages = File(dir, "messages")
    messages.bufferedWriter().use { w ->
        now.messages.forEachLine { line ->
            if (line.isNotBlank() && JSONObject(line).optString("characterId") != cid) w.write(line + "\n")
        }
        new.messages.forEachLine { w.write(rename(it) + "\n") }
    }
    val files = now.files.listFiles().orEmpty().associateBy { it.name } +
        new.files.listFiles().orEmpty().associateBy { "imp_" + it.name }
    val merged = File(dir, "merged.zip")
    write(app, Uri.fromFile(merged), now.data, messages, files)
    Uri.fromFile(merged)
}
