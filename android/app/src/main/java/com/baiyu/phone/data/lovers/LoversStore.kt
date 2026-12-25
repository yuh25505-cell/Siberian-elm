package com.baiyu.phone.data.lovers

import android.content.Context
import com.baiyu.phone.data.backup.FileRefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Letter(val id: String, val mine: Boolean, val text: String, val time: Long, val replyTo: String = "")

/** mine 为 true 是我问对方，false 是对方问我。 */
data class Question(val id: String, val text: String, val answer: String, val time: Long, val mine: Boolean = true)

/** 对方分享的歌曲、电影、书籍、游戏。kind 是 song / movie / book / game；歌曲的 summary 是歌手。 */
data class Share(val id: String, val kind: String, val title: String, val summary: String, val thoughts: String, val time: Long)

/** 每日足迹里的一条。time 是 HH:mm；skit 是小剧场卡片（第一行标题），空表示没有。 */
data class Act(val time: String, val text: String, val duration: String, val icon: String, val skit: String = "")

data class Comment(val id: String, val mine: Boolean, val text: String)

data class Moment(val id: String, val mine: Boolean, val text: String, val time: Long, val comments: List<Comment> = emptyList())

/** 某一天的心情日记，我的和对方的放在一起。 */
data class Diary(val mood: String, val text: String, val theirMood: String = "", val theirText: String = "")

/** 一次番茄钟专注。lines 是对方中途说过的话，breaks 是休息时的聊天。 */
data class Focus(val id: String, val task: String, val time: Long, val seconds: Long, val done: Boolean, val lines: List<String> = emptyList(), val breaks: List<String> = emptyList())

/** 相册里的一张。path 空表示文字图；text 是描述。 */
data class Photo(val id: String, val path: String, val text: String, val time: Long, val comments: List<Comment> = emptyList())

/** 一个角色的恋人空间。start 是在一起的第一天（yyyy-MM-dd），空表示还没记。diaries 的键是 yyyy-MM-dd。 */
data class LoveSpace(
    val start: String = "",
    val letters: List<Letter> = emptyList(),
    val questions: List<Question> = emptyList(),
    val moments: List<Moment> = emptyList(),
    val diaries: Map<String, Diary> = emptyMap(),
    val focuses: List<Focus> = emptyList(),
    val photos: List<Photo> = emptyList(),
    val background: String = "",
    val shares: List<Share> = emptyList(),
    val days: Map<String, List<Act>> = emptyMap()
)

/** 按角色编号存；有这个编号就算已开通。不再用到的图片文件会自动删掉。 */
class LoversStore private constructor(private val context: Context) {
    private val prefs = context.getSharedPreferences("lovers", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(
        parse(runCatching { JSONObject(prefs.getString("data", "{}").orEmpty()) }.getOrDefault(JSONObject())) { it }
    )
    val spaces = state.asStateFlow()

    fun open(cid: String) {
        if (cid !in state.value) save(state.value + (cid to LoveSpace()))
    }

    /** 关掉某个角色的空间：里面的说说、信、照片等全部清掉，以后可以重新开通。 */
    fun close(cid: String) {
        if (cid in state.value) save(state.value - cid)
    }

    /** 改某个角色的空间；没开通的不处理。 */
    fun update(cid: String, change: (LoveSpace) -> LoveSpace) {
        val old = state.value[cid] ?: return
        val next = change(old)
        save(state.value + (cid to next))
        diaryNotice(context, cid, old.diaries, next.diaries)
    }

    fun export(ids: Set<String>, refs: FileRefs): JSONObject =
        toJson(state.value.filterKeys { it in ids }) { if (it.startsWith("/")) refs.ref(it) else it }

    /** 导入备份：整份覆盖，备份里没有就清空。 */
    fun restore(data: JSONObject?, file: (String) -> String) = save(parse(data ?: JSONObject(), file))

    private fun files(v: Map<String, LoveSpace>): Set<String> =
        v.values.flatMap { s -> s.photos.map { it.path } + s.background }.filter { it.startsWith("/") }.toSet()

    private fun save(v: Map<String, LoveSpace>) {
        val unused = files(state.value) - files(v)
        state.value = v
        prefs.edit().putString("data", toJson(v) { it }.toString()).apply()
        unused.forEach { File(it).delete() }
    }

    private fun <T> array(list: List<T>, f: (T) -> JSONObject) =
        JSONArray().also { a -> list.forEach { a.put(f(it)) } }

    private fun <T> list(a: JSONArray?, f: (JSONObject) -> T): List<T> =
        if (a == null) emptyList() else (0 until a.length()).map { f(a.getJSONObject(it)) }

    private fun comments(list: List<Comment>) = array(list) {
        JSONObject().put("id", it.id).put("mine", it.mine).put("text", it.text)
    }

    private fun readComments(a: JSONArray?) = list(a) { c ->
        Comment(c.optString("id"), c.optBoolean("mine"), c.optString("text"))
    }

    private fun toJson(v: Map<String, LoveSpace>, path: (String) -> String): JSONObject {
        val root = JSONObject()
        v.forEach { (cid, s) ->
            val diaries = JSONObject()
            s.diaries.forEach { (day, d) ->
                diaries.put(
                    day,
                    JSONObject().put("mood", d.mood).put("text", d.text)
                        .put("theirMood", d.theirMood).put("theirText", d.theirText)
                )
            }
            val days = JSONObject()
            s.days.forEach { (day, acts) ->
                days.put(day, array(acts) {
                    JSONObject().put("time", it.time).put("text", it.text).put("duration", it.duration).put("icon", it.icon)
                        .put("skit", it.skit)
                })
            }
            root.put(
                cid,
                JSONObject().put("start", s.start)
                    .put("letters", array(s.letters) {
                        JSONObject().put("id", it.id).put("mine", it.mine).put("text", it.text)
                            .put("time", it.time).put("replyTo", it.replyTo)
                    })
                    .put("questions", array(s.questions) {
                        JSONObject().put("id", it.id).put("text", it.text).put("answer", it.answer).put("time", it.time).put("mine", it.mine)
                    })
                    .put("moments", array(s.moments) { m ->
                        JSONObject().put("id", m.id).put("mine", m.mine).put("text", m.text).put("time", m.time)
                            .put("comments", comments(m.comments))
                    })
                    .put("diaries", diaries)
                    .put("focuses", array(s.focuses) { f ->
                        JSONObject().put("id", f.id).put("task", f.task).put("time", f.time)
                            .put("seconds", f.seconds).put("done", f.done).put("lines", JSONArray(f.lines)).put("breaks", JSONArray(f.breaks))
                    })
                    .put("photos", array(s.photos) { p ->
                        JSONObject().put("id", p.id).put("path", path(p.path)).put("text", p.text).put("time", p.time)
                            .put("comments", comments(p.comments))
                    })
                    .put("background", path(s.background))
                    .put("shares", array(s.shares) {
                        JSONObject().put("id", it.id).put("kind", it.kind).put("title", it.title)
                            .put("summary", it.summary).put("thoughts", it.thoughts).put("time", it.time)
                    })
                    .put("days", days)
            )
        }
        return root
    }

    private fun parse(root: JSONObject, file: (String) -> String): Map<String, LoveSpace> {
        val out = LinkedHashMap<String, LoveSpace>()
        root.keys().forEach { cid ->
            val o = root.optJSONObject(cid) ?: return@forEach
            val diaries = HashMap<String, Diary>()
            o.optJSONObject("diaries")?.let { all ->
                all.keys().forEach { day ->
                    val x = all.getJSONObject(day)
                    diaries[day] = Diary(x.optString("mood"), x.optString("text"), x.optString("theirMood"), x.optString("theirText"))
                }
            }
            val days = HashMap<String, List<Act>>()
            o.optJSONObject("days")?.let { all ->
                all.keys().forEach { day ->
                    days[day] = list(all.optJSONArray(day)) { x ->
                        Act(x.optString("time"), x.optString("text"), x.optString("duration"), x.optString("icon"), x.optString("skit"))
                    }
                }
            }
            out[cid] = LoveSpace(
                o.optString("start"),
                list(o.optJSONArray("letters")) { x ->
                    Letter(x.optString("id"), x.optBoolean("mine"), x.optString("text"), x.optLong("time"), x.optString("replyTo"))
                },
                list(o.optJSONArray("questions")) { x ->
                    Question(x.optString("id"), x.optString("text"), x.optString("answer"), x.optLong("time"), x.optBoolean("mine", true))
                },
                list(o.optJSONArray("moments")) { x ->
                    Moment(
                        x.optString("id"), x.optBoolean("mine"), x.optString("text"), x.optLong("time"),
                        readComments(x.optJSONArray("comments"))
                    )
                },
                diaries,
                list(o.optJSONArray("focuses")) { x ->
                    val lines = x.optJSONArray("lines")
                    val breaks = x.optJSONArray("breaks")
                    Focus(
                        x.optString("id"), x.optString("task"), x.optLong("time"), x.optLong("seconds"), x.optBoolean("done"),
                        if (lines == null) emptyList() else (0 until lines.length()).map { lines.optString(it) },
                        if (breaks == null) emptyList() else (0 until breaks.length()).map { breaks.optString(it) }
                    )
                },
                list(o.optJSONArray("photos")) { x ->
                    Photo(
                        x.optString("id"), file(x.optString("path")), x.optString("text"), x.optLong("time"),
                        readComments(x.optJSONArray("comments"))
                    )
                },
                file(o.optString("background")),
                list(o.optJSONArray("shares")) { x ->
                    Share(
                        x.optString("id"), x.optString("kind"), x.optString("title"), x.optString("summary"),
                        x.optString("thoughts"), x.optLong("time")
                    )
                },
                days
            )
        }
        return out
    }

    companion object {
        @Volatile private var instance: LoversStore? = null
        fun get(ctx: Context): LoversStore = instance ?: synchronized(this) {
            instance ?: LoversStore(ctx.applicationContext).also { instance = it }
        }
    }
}
