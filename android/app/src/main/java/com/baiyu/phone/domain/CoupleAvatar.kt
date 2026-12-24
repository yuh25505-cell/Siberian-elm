package com.baiyu.phone.domain

import android.content.Context
import android.net.Uri
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.settings.CouplePair
import com.baiyu.phone.data.settings.CoupleStore
import com.baiyu.phone.data.settings.LookStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 情侣头像：给AI的提示词、AI换情头/设新情头的指令、把一对情头真正换上。 */
object CoupleAvatar {

    fun prompt(ctx: Context, cid: String): String {
        val c = CoupleStore.get(ctx).of(cid)
        return buildString {
            append(SparkPrompt.of(ctx, cid))
            append(CharGift.prompt(ctx))
            if (c.enabled) {
                append("\n# 关于情侣头像的重要信息\n- 你和用户正在使用情侣头像。\n")
                if (c.description.isNotBlank()) append("- 这对情侣头像是这样的：${c.description}。\n")
            }
            if (c.pairs.isNotEmpty()) {
                append("\n# 可用的情侣头像库\n你可以根据当前的对话氛围、情感状态或剧情发展，主动更换我们两人的情侣头像。\n可用列表:\n")
                c.pairs.forEach { append("- (ID: ").append(it.id).append(") 描述: ").append(it.description).append("\n") }
            }
            append("- **更换情侣头像(库中已有)**: `{\"type\": \"change_couple_avatar\", \"avatar_id\": \"情头ID\"}` (根据上下文选择最合适的一对)\n")
            append(
                "- **【设置新情头】**: 当用户发送了图片（一张或两张）并表示想换情头时使用。指令：" +
                    "`{\"type\": \"set_new_couple_avatar\", \"description\": \"描述\", \"user_img_index\": 0, \"char_img_index\": 1}`。\n" +
                    "  * 规则：**如果用户只发了一张图，系统默认该图是给你的，用户的头像保持不变（此时忽略index参数）。** " +
                    "如果发了两张，请根据用户描述分配 index。\n"
            )
        }
    }

    /** 从 AI 的指令里找出换情头、设新情头并执行（买礼物、点外卖也在这里转交），返回做了几件。 */
    fun apply(app: BaiyuApp, cid: String, name: String, items: List<JSONObject>): Int {
        var count = CharGift.apply(app, cid, name, items)
        items.lastOrNull { it.optString("type") == "change_couple_avatar" }?.let { o ->
            val pair = CoupleStore.get(app).of(cid).pairs.firstOrNull { it.id == o.optString("avatar_id") }
            if (pair != null) {
                CoroutineScope(Dispatchers.IO).launch {
                    use(app, cid, pair)
                    tip(app, cid, "[$name 觉得现在的氛围很适合，将情侣头像更换为：${pair.description}]", MessageType.PAT)
                }
                count++
            }
        }
        items.lastOrNull { it.optString("type") == "set_new_couple_avatar" }?.let { o ->
            CoroutineScope(Dispatchers.IO).launch { setNew(app, cid, o) }
            count++
        }
        return count
    }

    /** 把这对情头换上：双方头像都复制一份用（以后删库里的不影响当前头像），并打开情侣头像模式。 */
    suspend fun use(app: BaiyuApp, cid: String, pair: CouplePair) {
        val charPath = copy(app, pair.charAvatar)
        val myPath = copy(app, pair.userAvatar)
        if (charPath != null) app.db.characterDao().setAvatar(cid, charPath)
        if (myPath != null) LookStore.get(app).pick(LookStore.myAvatar(cid), myPath)
        CoupleStore.get(app).setMode(cid, true, pair.description)
    }

    /** 用户最近发的图片设成新情头，并存进情头库。只有一张图时归对方，我的头像不变。 */
    private suspend fun setNew(app: BaiyuApp, cid: String, o: JSONObject) {
        val recent = app.db.messageDao().recentDone(cid, 60).filter { it.role == "user" }.take(10).reversed()
        val images = recent.filter { it.type == MessageType.IMAGE && it.extra.isNotBlank() && File(it.extra).isFile }
            .map { it.extra }
        if (images.isEmpty()) {
            tip(app, cid, "（挠头）我没找到图片呀？你再发一次试试？", MessageType.TEXT)
            return
        }
        val mine: String
        val theirs: String
        if (images.size == 1) {
            mine = LookStore.get(app).value.value.picks[LookStore.myAvatar(cid)].orEmpty()
            theirs = images[0]
        } else {
            mine = images.getOrNull(o.optInt("user_img_index", 0)) ?: images[0]
            theirs = images.getOrNull(o.optInt("char_img_index", 1)) ?: images[1]
        }
        val desc = o.optString("description").trim()
        val pair = CouplePair(
            id = "couple_${System.currentTimeMillis()}",
            userAvatar = copy(app, mine).orEmpty(),
            charAvatar = copy(app, theirs).orEmpty(),
            description = desc.ifBlank {
                "保存于 ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date())}"
            }
        )
        CoupleStore.get(app).addPair(cid, pair)
        use(app, cid, pair)
        CoupleStore.get(app).setMode(cid, true, desc.ifBlank { "甜蜜的情侣头像" })
        tip(app, cid, "[已更换情侣头像，并存入库中]", MessageType.PAT)
    }

    private suspend fun copy(app: BaiyuApp, path: String): String? {
        if (path.isBlank() || !File(path).isFile) return null
        return app.avatars.saveFromUri(Uri.fromFile(File(path)))
    }

    private suspend fun tip(app: BaiyuApp, cid: String, text: String, type: String) {
        app.db.messageDao().save(
            MessageEntity(newId(), cid, "assistant", text, MessageStatus.DONE, System.currentTimeMillis(), type)
        )
    }
}
