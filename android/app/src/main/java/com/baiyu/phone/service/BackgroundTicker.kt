package com.baiyu.phone.service

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.settings.BackgroundStore
import com.baiyu.phone.data.settings.Relation
import com.baiyu.phone.data.settings.RelationStore
import com.baiyu.phone.domain.ChatExtras
import com.baiyu.phone.domain.RelationFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.random.Random

/** 后台活动：应用开在屏幕上时，每隔一段时间按频率叫醒角色自己行动。 */
class BackgroundTicker(private val app: BaiyuApp) : Application.ActivityLifecycleCallbacks {

    @Volatile private var visible = 0

    fun start() {
        app.registerActivityLifecycleCallbacks(this)
        CoroutineScope(Dispatchers.IO).launch {
            val store = BackgroundStore.get(app)
            while (true) {
                delay(store.config.value.seconds * 1000L)
                runCatching { tick(store) }
            }
        }
    }

    private suspend fun tick(store: BackgroundStore) {
        val config = store.config.value
        if (!config.enabled || visible <= 0 || !app.apiSettings.config.value.ready) return
        val dao = app.db.messageDao()
        val relations = RelationStore.get(app)
        app.db.characterDao().list().filter { !it.isGroup }.forEach { c ->
            val relation = relations.of(c.id)
            if (relation.status == Relation.BLOCKED_BY_USER) {
                val wait = (relations.value.value.cooldownHours * 3_600_000).toLong()
                if (System.currentTimeMillis() - relation.since > wait) RelationFlow.aiApply(app, c.id)
            }
            if (relation.status != Relation.FRIEND) return@forEach
            val chance = when (config.levels[c.id]) {
                "low" -> 0.3
                "medium" -> 0.5
                "high" -> 0.8
                else -> return@forEach
            }
            if (AppState.openChatId == c.id || dao.busy(c.id).first()) return@forEach
            val last = dao.latestDoneAt(c.id)
            if (last != null && System.currentTimeMillis() - last < config.seconds * 1000L) return@forEach
            if (Random.nextDouble() >= chance) return@forEach

            val now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("M月d日 HH:mm"))
            val hint = "[系统提示：现在是$now。这是你的一次后台独立行动，用户没有发新消息。请按你的人设选一件事主动去做：" +
                "给用户发消息（有快到时间的约定就先提醒，其次接着没聊完的话题）、更新状态、发动态、给最近的动态点赞或评论、" +
                "发微博、评论微博、在已开通的情侣空间里活动，或者时机合适时用 {\"type\": \"video_call_request\"} 给用户打视频。]" +
                ChatExtras.weiboPrompt(c.id, c.name)
            // 每个聊天只留一条后台提示，编号固定，新的盖掉旧的
            dao.save(MessageEntity("bg_${c.id}", c.id, "user", hint, MessageStatus.DONE, System.currentTimeMillis(), MessageType.HINT))
            ReplyService.start(app, c.id)
        }
    }

    override fun onActivityStarted(activity: Activity) {
        visible++
    }

    override fun onActivityStopped(activity: Activity) {
        visible--
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
