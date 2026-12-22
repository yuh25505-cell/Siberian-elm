package com.baiyu.phone.domain.lovers

import com.baiyu.phone.common.newId
import com.baiyu.phone.data.lovers.Comment
import com.baiyu.phone.data.lovers.Diary
import com.baiyu.phone.data.lovers.Letter
import com.baiyu.phone.data.lovers.LoveSpace
import com.baiyu.phone.data.lovers.LoversStore
import com.baiyu.phone.data.lovers.Moment
import com.baiyu.phone.data.lovers.Photo
import com.baiyu.phone.data.lovers.Question
import com.baiyu.phone.data.lovers.Share
import org.json.JSONObject
import java.time.LocalDate

/** 聊天时角色主动在情侣空间做事的指令（写法照网页版）。 */
object LoversActions {

    val PROMPT = """

**情侣空间指令** (只在合适的时候用，放进 chatResponse 数组；收到情书要用 ls_letter 回信)
- 发说说: {"type": "ls_moment", "content": "内容"}
- 评论说说: {"type": "ls_comment", "momentIndex": 0, "commentText": "评论"} (0代表最新一条)
- 发照片: {"type": "ls_photo", "description": "照片的文字描述"}
- 评论照片: {"type": "ls_photo_comment", "photoTimestamp": 照片的时间戳, "commentText": "评论"}
- 提问: {"type": "ls_ask_question", "questionText": "问题"}
- 回答: {"type": "ls_answer_question", "questionId": "问题编号", "answerText": "回答"}
- 写情书/回信: {"type": "ls_letter", "content": "正文"}
- 分享: {"type": "ls_share", "shareType": "song、movie、book、game 之一", "title": "名字", "artist": "歌手(只有歌曲填)", "summary": "简介", "thoughts": "感想"}
- 写今天的日记: {"type": "ls_diary_entry", "emoji": "一个emoji", "diary": "内容"}
""".trimEnd() + "\n"

    /** 执行这些指令，返回做了几件。没开通空间的什么也不做。 */
    fun apply(store: LoversStore, cid: String, items: List<JSONObject>): Int {
        var count = 0
        items.forEachIndexed { i, o ->
            val space = store.spaces.value[cid] ?: return count
            val next = change(space, o, System.currentTimeMillis() + i) ?: return@forEachIndexed
            store.update(cid) { next }
            count++
        }
        return count
    }

    private fun change(s: LoveSpace, o: JSONObject, now: Long): LoveSpace? {
        fun text(key: String) = o.optString(key).trim().takeIf { it.isNotEmpty() }
        return when (o.optString("type")) {
            "ls_moment" -> text("content")?.let { s.copy(moments = listOf(Moment(newId(), false, it, now)) + s.moments) }
            "ls_comment" -> text("commentText")?.let { words ->
                val target = s.moments.sortedByDescending { it.time }.getOrNull(o.optInt("momentIndex")) ?: return null
                s.copy(moments = s.moments.map {
                    if (it.id == target.id) it.copy(comments = it.comments + Comment(newId(), false, words)) else it
                })
            }
            "ls_photo" -> text("description")?.let { s.copy(photos = listOf(Photo(newId(), "", it, now)) + s.photos) }
            "ls_photo_comment" -> text("commentText")?.let { words ->
                val at = o.optLong("photoTimestamp")
                if (s.photos.none { it.time == at }) return null
                s.copy(photos = s.photos.map {
                    if (it.time == at) it.copy(comments = it.comments + Comment(newId(), false, words)) else it
                })
            }
            "ls_ask_question" -> text("questionText")?.let {
                s.copy(questions = listOf(Question(newId(), it, "", now, false)) + s.questions)
            }
            "ls_answer_question" -> text("answerText")?.let { words ->
                val id = o.optString("questionId")
                if (s.questions.none { it.id == id && it.mine }) return null
                s.copy(questions = s.questions.map { if (it.id == id && it.mine) it.copy(answer = words) else it })
            }
            "ls_letter" -> text("content")?.let { body ->
                val replyTo = s.letters.filter { it.mine }.maxByOrNull { it.time }
                    ?.takeIf { mine -> s.letters.none { it.replyTo == mine.id } }?.id.orEmpty()
                s.copy(letters = listOf(Letter(newId(), false, body, now, replyTo)) + s.letters)
            }
            "ls_share" -> text("title")?.let {
                val kind = o.optString("shareType").ifBlank { "song" }
                val summary = if (kind == "song") o.optString("artist") else o.optString("summary")
                s.copy(shares = listOf(Share(newId(), kind, it, summary.trim(), o.optString("thoughts").trim(), now)) + s.shares)
            }
            "ls_diary_entry" -> text("diary")?.let {
                val day = LocalDate.now().toString()
                val old = s.diaries[day] ?: Diary("", "")
                val mood = o.optString("emoji").ifBlank { "😊" }
                s.copy(diaries = s.diaries + (day to old.copy(theirMood = mood, theirText = it)))
            }
            else -> null
        }
    }
}
