package com.baiyu.phone.data.settings

import android.content.Context
import com.baiyu.phone.data.backup.FileRefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.File

/** 一个聊天的外观：气泡主题（空 = 默认）、字号、单独的聊天背景图（空 = 用全局背景）。 */
data class ChatLook(
    val theme: String = "",
    val fontSize: Int = DEFAULT_SIZE,
    val background: String = "",
    /** 页面模板原文，空 = 默认模板。 */
    val template: String = "",
    /** 心声样式（VoiceStyle 的编码），空 = 默认。 */
    val voice: String = ""
) {
    companion object {
        const val DEFAULT_SIZE = 16
        const val MIN_SIZE = 12
        const val MAX_SIZE = 20
    }
}

data class ChatLooks(
    val global: String = "",
    val chats: Map<String, ChatLook> = emptyMap()
) {
    fun of(cid: String): ChatLook = chats[cid] ?: ChatLook()

    /** 单独设的背景优先，没有就用全局背景。 */
    fun backgroundOf(cid: String): String = of(cid).background.ifBlank { global }
}

/** 聊天外观。 */
class ChatLookStore private constructor(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("chatlook", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<ChatLooks> = state

    fun set(cid: String, look: ChatLook) {
        val old = state.value.of(cid).background
        save(state.value.copy(chats = state.value.chats + (cid to look)))
        deleteIfUnused(old)
    }

    fun setGlobal(path: String) {
        val old = state.value.global
        save(state.value.copy(global = path))
        deleteIfUnused(old)
    }

    /** 清掉所有单独设的聊天背景，返回清了几个。 */
    fun clearBackgrounds(): Int {
        val old = state.value.chats.values.map { it.background }.filter { it.isNotBlank() }
        save(state.value.copy(chats = state.value.chats.mapValues { it.value.copy(background = "") }))
        old.forEach { deleteIfUnused(it) }
        return old.size
    }

    /** 备份导出：图片换成备份里的编号，已经删掉的角色不带。 */
    fun export(refs: FileRefs, ids: Set<String>): JSONObject {
        val chats = JSONObject()
        state.value.chats.forEach { (id, look) ->
            if (id in ids) chats.put(id, encode(look, refs.ref(look.background)))
        }
        return JSONObject().put("global", refs.ref(state.value.global)).put("chats", chats)
    }

    /** 导入备份覆盖：备份里没有就回到默认。 */
    fun restore(o: JSONObject?, file: (String) -> String) = save(parse(o, file))

    private fun encode(look: ChatLook, background: String) = JSONObject()
        .put("theme", look.theme)
        .put("fontSize", look.fontSize)
        .put("background", background)
        .put("template", look.template)
        .put("voice", look.voice)

    private fun parse(o: JSONObject?, file: (String) -> String): ChatLooks {
        if (o == null) return ChatLooks()
        val chats = HashMap<String, ChatLook>()
        o.optJSONObject("chats")?.let { c ->
            c.keys().forEach { id ->
                val v = c.optJSONObject(id) ?: return@forEach
                chats[id] = ChatLook(
                    v.optString("theme"),
                    v.optInt("fontSize", ChatLook.DEFAULT_SIZE).coerceIn(ChatLook.MIN_SIZE, ChatLook.MAX_SIZE),
                    file(v.optString("background")),
                    v.optString("template"),
                    v.optString("voice")
                )
            }
        }
        return ChatLooks(file(o.optString("global")), chats)
    }

    private fun deleteIfUnused(path: String) {
        if (path.isBlank()) return
        val s = state.value
        if (path != s.global && s.chats.values.none { it.background == path }) File(path).delete()
    }

    private fun save(v: ChatLooks) {
        state.value = v
        val chats = JSONObject()
        v.chats.forEach { (id, look) -> chats.put(id, encode(look, look.background)) }
        prefs.edit().putString("data", JSONObject().put("global", v.global).put("chats", chats).toString()).apply()
    }

    private fun read(): ChatLooks {
        val raw = prefs.getString("data", null) ?: return ChatLooks()
        return runCatching { parse(JSONObject(raw)) { it } }.getOrDefault(ChatLooks())
    }

    companion object {
        @Volatile private var instance: ChatLookStore? = null

        fun get(ctx: Context): ChatLookStore = instance ?: synchronized(this) {
            instance ?: ChatLookStore(ctx.applicationContext).also { instance = it }
        }

        /** 给拼提示词用：应用启动时已经建好，这里不用再传 Context。 */
        fun voiceOf(cid: String): VoiceStyle =
            VoiceStyle.decode(instance?.value?.value?.of(cid)?.voice.orEmpty())
    }
}
