package com.baiyu.phone.data.space

import android.content.Context
import com.baiyu.phone.data.backup.FileRefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.File

/** 动态和相册的保存。改完后不再用到的图片文件会自动删掉。 */
class SpaceStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("space", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(load())
    val value: StateFlow<Space> = state

    @Synchronized
    fun update(change: (Space) -> Space) {
        val old = state.value
        val next = change(old)
        state.value = next
        prefs.edit().putString("data", SpaceJson.write(next) { it }.toString()).apply()
        (old.files() - next.files()).forEach { File(it).delete() }
    }

    fun updatePost(id: String, change: (SpacePost) -> SpacePost) =
        update { s -> s.copy(posts = s.posts.map { if (it.id == id) change(it) else it }) }

    fun export(refs: FileRefs): JSONObject = SpaceJson.write(state.value) { refs.ref(it) }

    /** 导入备份覆盖：备份里没有就清空。 */
    fun restore(o: JSONObject?, file: (String) -> String) = update { SpaceJson.read(o, file) }

    private fun load(): Space {
        val raw = prefs.getString("data", null) ?: return Space()
        return runCatching { SpaceJson.read(JSONObject(raw)) { it } }.getOrDefault(Space())
    }

    companion object {
        @Volatile
        private var instance: SpaceStore? = null

        fun get(ctx: Context): SpaceStore = instance ?: synchronized(this) {
            instance ?: SpaceStore(ctx.applicationContext).also { instance = it }
        }
    }
}
