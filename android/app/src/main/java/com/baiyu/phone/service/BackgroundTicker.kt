package com.baiyu.phone.service

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.MessageStatus
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.settings.BackgroundStore
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.data.settings.Relation
import com.baiyu.phone.data.settings.RelationStore
import com.baiyu.phone.domain.ChatExtras
import com.baiyu.phone.domain.GroupActivity
import com.baiyu.phone.domain.RelationFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.random.Random

/** 后台活动：每隔一段时间按频率叫醒角色自己行动，群聊按各自的间隔聊天，软件切走后靠 KeepAliveService 继续跑。 */
class BackgroundTicker(private val app: BaiyuApp) : Application.ActivityLifecycleCallbacks {

    private var visible = 0
    private var current: Activity? = null

    /** 总开关开着，或者有群开了后台活动。 */
    @Volatile
    private var wanted = false

    /** 软件切走时正开着的聊天，回来时放回去。 */
    private var hiddenChat: String? = null

    fun start() {
        app.registerActivityLifecycleCallbacks(this)
        val store = BackgroundStore.get(app)
        CoroutineScope(Dispatchers.Main).launch {
            combine(store.config, LookStore.get(app).value, app.characters.all()) { config, looks, chats ->
                config.enabled || chats.any { it.isGroup && GroupActivity.seconds(looks.picks, it.id) != null }
            }.distinctUntilChanged().collect { on ->
                wanted = on
                if (on) {
                    KeepAliveService.start(app)
                    current?.let { askBattery(it) }
                } else {
                    KeepAliveService.stop(app)
                    prefs().edit().putBoolean(ASKED, false).apply()
                }
            }
        }
        CoroutineScope(Dispatchers.IO).launch {
            while (true) {
                delay(store.config.value.seconds * 1000L)
                runCatching { tick(store) }
            }
        }
        CoroutineScope(Dispatchers.IO).launch {
            while (true) {
                delay(GroupActivity.MIN_SECONDS * 1000L)
                runCatching { groupTick() }
            }
        }
    }

    private fun prefs() = app.getSharedPreferences("keepalive", Context.MODE_PRIVATE)

    /** 请系统别为了省电停掉后台，每次打开后台活动只问一次。 */
    private fun askBattery(activity: Activity) {
        val power = app.getSystemService(PowerManager::class.java)
        if (power.isIgnoringBatteryOptimizations(app.packageName) || prefs().getBoolean(ASKED, false)) return
        prefs().edit().putBoolean(ASKED, true).apply()
        runCatching {
            activity.startActivity(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:${app.packageName}")
                )
            )
        }
    }

    private suspend fun tick(store: BackgroundStore) {
        val config = store.config.value
        if (!config.enabled || !app.apiSettings.config.value.ready) return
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
            wake(c.id, hint)
        }
    }

    /** 开了后台活动的群，安静超过设定的间隔就让成员自己聊几句。 */
    private suspend fun groupTick() {
        if (!app.apiSettings.config.value.ready) return
        val dao = app.db.messageDao()
        val picks = LookStore.get(app).value.value.picks
        app.db.characterDao().list().filter { it.isGroup }.forEach { c ->
            val seconds = GroupActivity.seconds(picks, c.id) ?: return@forEach
            if (AppState.openChatId == c.id || dao.busy(c.id).first()) return@forEach
            // 回复失败也会更新时间，避免接口出错时每分钟都重试
            if (System.currentTimeMillis() - c.updatedAt < seconds * 1000L) return@forEach
            wake(c.id, GroupActivity.hint())
        }
    }

    private suspend fun wake(cid: String, hint: String) {
        val dao = app.db.messageDao()
        // 每个聊天只留一条后台提示，编号固定，新的盖掉旧的
        dao.save(MessageEntity("bg_$cid", cid, "user", hint, MessageStatus.DONE, System.currentTimeMillis(), MessageType.HINT))
        // 系统不让在后台启动时，把提示删掉，免得下次聊天时AI照着做
        runCatching { ReplyService.start(app, cid) }.onFailure { dao.delete("bg_$cid") }
    }

    override fun onActivityStarted(activity: Activity) {
        if (visible == 0) {
            if (AppState.openChatId == null) AppState.openChatId = hiddenChat
            hiddenChat = null
        }
        visible++
    }

    override fun onActivityStopped(activity: Activity) {
        visible--
        if (visible <= 0) {
            // 切走后就不算“正在看”，回复完照样弹通知
            hiddenChat = AppState.openChatId
            AppState.openChatId = null
        }
    }

    override fun onActivityResumed(activity: Activity) {
        current = activity
        if (wanted) {
            KeepAliveService.start(app)
            askBattery(activity)
        }
    }

    override fun onActivityPaused(activity: Activity) {
        current = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit

    private companion object {
        const val ASKED = "asked"
    }
}
