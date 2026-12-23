package com.baiyu.phone.data.settings

import android.content.Context
import com.baiyu.phone.data.backup.FileRefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import java.io.File
import kotlin.math.abs

/** 全局路人头像库：论坛、微博里既不是我也不是角色的人，按名字从这里取头像，同一个名字永远是同一张。 */
class PasserbyStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("passerby", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<List<String>> = state

    fun add(paths: List<String>) = save(state.value + paths.filter { it.isNotBlank() })

    fun remove(path: String) {
        save(state.value - path)
        if (!path.startsWith("http") && path !in state.value) File(path).delete()
    }

    /** 备份导出：图片换成备份里的编号。 */
    fun export(refs: FileRefs): JSONArray {
        val a = JSONArray()
        state.value.forEach { a.put(refs.ref(it)) }
        return a
    }

    /** 导入备份覆盖：备份里没有就清空。 */
    fun restore(a: JSONArray?, file: (String) -> String) {
        val list = ArrayList<String>()
        if (a != null) {
            for (i in 0 until a.length()) file(a.optString(i)).takeIf { it.isNotBlank() }?.let { list.add(it) }
        }
        save(list)
    }

    private fun save(v: List<String>) {
        state.value = v
        prefs.edit().putString("data", JSONArray(v).toString()).apply()
    }

    private fun read(): List<String> {
        val raw = prefs.getString("data", null) ?: return emptyList()
        return runCatching {
            val a = JSONArray(raw)
            (0 until a.length()).map { a.getString(it) }
        }.getOrDefault(emptyList())
    }

    companion object {
        @Volatile
        private var instance: PasserbyStore? = null

        fun get(ctx: Context): PasserbyStore = instance ?: synchronized(this) {
            instance ?: PasserbyStore(ctx.applicationContext).also { instance = it }
        }

        /** 和网页版同一套算法：名字转数字再取余，库是空的就返回空（显示名字第一个字）。 */
        fun pick(lib: List<String>, name: String): String {
            if (lib.isEmpty()) return ""
            var h = 0L
            for (c in name) h = c.code + ((h.toInt() shl 5).toLong() - h)
            return lib[(abs(h) % lib.size).toInt()]
        }
    }
}
