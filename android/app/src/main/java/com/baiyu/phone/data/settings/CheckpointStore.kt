package com.baiyu.phone.data.settings

import android.content.Context
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.backup.BackupCodec
import com.baiyu.phone.data.backup.FileRefs
import com.baiyu.phone.data.entity.MessageEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 一个存档：那一刻聊天里的全部消息（含心声）。 */
data class Checkpoint(val id: String, val name: String, val time: Long, val messages: List<MessageEntity>)

/** 时间轴存档，每个聊天一个文件。 */
class CheckpointStore private constructor(context: Context) {

    private val dir = File(context.filesDir, "checkpoints")

    /** 新的在前。 */
    @Synchronized
    fun list(cid: String): List<Checkpoint> {
        val a = read(cid)
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val ms = o.getJSONArray("messages")
            Checkpoint(
                o.getString("id"),
                o.optString("name"),
                o.optLong("time"),
                (0 until ms.length()).map { j -> BackupCodec.message(ms.getJSONObject(j)) { it } }
            )
        }.sortedByDescending { it.time }
    }

    @Synchronized
    fun add(cid: String, name: String, messages: List<MessageEntity>) {
        val ms = JSONArray()
        messages.forEach { ms.put(plain(it)) }
        val a = read(cid)
        a.put(
            JSONObject().put("id", newId()).put("name", name)
                .put("time", System.currentTimeMillis()).put("messages", ms)
        )
        write(cid, a)
    }

    @Synchronized
    fun remove(cid: String, id: String) {
        val a = read(cid)
        val next = JSONArray()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            if (o.getString("id") != id) next.put(o)
        }
        write(cid, next)
    }

    /** 备份用：图片换成备份里的编号。 */
    @Synchronized
    fun export(refs: FileRefs, ids: Set<String>): JSONObject {
        val out = JSONObject()
        ids.forEach { cid ->
            val a = read(cid)
            if (a.length() > 0) out.put(cid, convert(a) { BackupCodec.message(BackupCodec.message(it) { p -> p }, refs) })
        }
        return out
    }

    /** 导入备份：原来的存档全部清掉，换成备份里的。 */
    @Synchronized
    fun restore(o: JSONObject?, file: (String) -> String) {
        dir.deleteRecursively()
        if (o == null) return
        o.keys().forEach { cid ->
            val a = o.optJSONArray(cid) ?: return@forEach
            write(cid, convert(a) { plain(BackupCodec.message(it, file)) })
        }
    }

    private fun convert(a: JSONArray, f: (JSONObject) -> JSONObject): JSONArray {
        val out = JSONArray()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            val ms = o.getJSONArray("messages")
            val next = JSONArray()
            for (j in 0 until ms.length()) next.put(f(ms.getJSONObject(j)))
            out.put(
                JSONObject().put("id", o.getString("id")).put("name", o.optString("name"))
                    .put("time", o.optLong("time")).put("messages", next)
            )
        }
        return out
    }

    private fun plain(m: MessageEntity) = JSONObject()
        .put("id", m.id).put("characterId", m.characterId).put("role", m.role)
        .put("content", m.content).put("status", m.status).put("createdAt", m.createdAt)
        .put("type", m.type).put("extra", m.extra).put("sender", m.sender)

    private fun fileOf(cid: String) = File(dir, cid.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json")

    private fun read(cid: String): JSONArray {
        val f = fileOf(cid)
        if (!f.isFile) return JSONArray()
        return runCatching { JSONArray(f.readText()) }.getOrDefault(JSONArray())
    }

    private fun write(cid: String, a: JSONArray) {
        dir.mkdirs()
        fileOf(cid).writeText(a.toString())
    }

    companion object {
        @Volatile
        private var instance: CheckpointStore? = null

        fun get(context: Context): CheckpointStore =
            instance ?: synchronized(this) {
                instance ?: CheckpointStore(context.applicationContext).also { instance = it }
            }
    }
}
