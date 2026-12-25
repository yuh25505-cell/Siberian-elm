package com.baiyu.phone.data.lovers

import android.content.Context
import androidx.room.withTransaction
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.PendingChat
import com.baiyu.phone.common.PendingLovers
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.domain.lovers.LoversRunner
import com.baiyu.phone.net.ChatClient
import com.baiyu.phone.service.ReplyService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * 我写或改了日记：聊天里放提醒卡片和只给AI看的提示，跳进聊天让对方主动聊；
 * 对方这天还没写日记的话，在后台写，离开情侣空间也不会断。
 */
internal fun diaryNotice(context: Context, cid: String, old: Map<String, Diary>, new: Map<String, Diary>) {
    val changed = new.entries.firstOrNull { (day, d) ->
        d.text.isNotBlank() && (old[day]?.text != d.text || old[day]?.mood != d.mood)
    } ?: return
    val day = changed.key
    val diary = changed.value
    val app = context.applicationContext as BaiyuApp
    val scope = CoroutineScope(Dispatchers.Main)
    scope.launch {
        val shown = "我刚刚写了心情日记哦，你也快去看看吧！"
        val card = JSONObject().put("head", "${diary.mood} 一封来自心情日记的提醒")
            .put("content", shown).put("foot", "情侣空间").put("lovers", true)
        val hint = "[系统指令：用户刚刚在情侣空间写了 $day 的日记。心情是: ${diary.mood}，内容是: \"${diary.text}\"。" +
            "请以你的角色口吻，就这篇日记主动开启一段新的对话。]"
        val now = System.currentTimeMillis()
        app.db.withTransaction {
            val dao = app.db.messageDao()
            dao.save(MessageEntity(newId(), cid, "user", shown, MessageStatus.DONE, now, MessageType.KK_ITEM, card.toString()))
            dao.save(MessageEntity(newId(), cid, "user", hint, MessageStatus.DONE, now + 1, MessageType.HINT))
            app.db.characterDao().touch(cid, "[心情日记]", now)
        }
        PendingLovers.dismiss?.invoke()
        PendingChat.id = cid
        if (app.apiSettings.config.value.ready) ReplyService.start(app, cid)
    }
    if (diary.theirText.isNotBlank()) return
    scope.launch {
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) return@launch
        val character = app.db.characterDao().get(cid) ?: return@launch
        try {
            val (mood, text) = LoversRunner(ChatClient()).diary(cfg, character, day, diary.mood, diary.text)
            LoversStore.get(app).update(cid) { s ->
                val current = s.diaries[day] ?: return@update s
                s.copy(diaries = s.diaries + (day to current.copy(theirMood = mood, theirText = text)))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 写失败了，日记页仍可以点“请TA写日记”
        }
    }
}
