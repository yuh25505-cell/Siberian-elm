package com.baiyu.phone

import com.baiyu.phone.data.settings.ErrorLog
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.backup.BackupExporter
import com.baiyu.phone.data.backup.BackupImporter
import com.baiyu.phone.data.files.AvatarStore
import com.baiyu.phone.data.memory.MemoryStore
import com.baiyu.phone.data.repo.CharacterRepository
import com.baiyu.phone.data.repo.ChatRepository
import com.baiyu.phone.data.repo.StickerRepository
import com.baiyu.phone.data.repo.WorldBookRepository
import com.baiyu.phone.data.settings.ApiSettingsStore
import com.baiyu.phone.data.settings.ChatLookStore
import com.baiyu.phone.data.settings.DesktopStore
import com.baiyu.phone.data.settings.FontStore
import com.baiyu.phone.data.settings.Relation
import com.baiyu.phone.data.settings.RelationStore
import com.baiyu.phone.data.settings.ThemeSettingsStore
import com.baiyu.phone.data.settings.WalletStore
import com.baiyu.phone.data.tukey.TukeyStore
import com.baiyu.phone.data.weibo.WeiboStore
import com.baiyu.phone.domain.BackupRunner
import com.baiyu.phone.domain.CardImporter
import com.baiyu.phone.domain.ChatExtras
import com.baiyu.phone.domain.RelationFlow
import com.baiyu.phone.domain.SummaryRunner
import com.baiyu.phone.domain.call.CallController
import com.baiyu.phone.domain.call.CallRunner
import com.baiyu.phone.domain.weibo.WeiboCommentRunner
import com.baiyu.phone.service.BackgroundTicker
import com.baiyu.phone.service.ReplyService
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class BaiyuApp : Application() {

    val db: AppDatabase by lazy { AppDatabase.build(this) }
    val avatars: AvatarStore by lazy { AvatarStore(this) }
    val wallet: WalletStore by lazy { WalletStore(this) }
    val repository: ChatRepository by lazy { ChatRepository(db, wallet) }
    val characters: CharacterRepository by lazy { CharacterRepository(db, avatars) }
    val worldBooks: WorldBookRepository by lazy { WorldBookRepository(db) }
    val stickers: StickerRepository by lazy { StickerRepository(this, db, avatars) }
    val cardImporter: CardImporter by lazy { CardImporter(this, db, avatars) }
    val apiSettings: ApiSettingsStore by lazy { ApiSettingsStore(this) }
    val themeSettings: ThemeSettingsStore by lazy { ThemeSettingsStore(this) }
    val desktop: DesktopStore by lazy { DesktopStore(this, avatars) }
    val fonts: FontStore by lazy { FontStore(this, avatars) }
    val tukey: TukeyStore by lazy { TukeyStore(this, avatars) }
    val weibo: WeiboStore by lazy { WeiboStore(this, avatars) }
    val weiboComments: WeiboCommentRunner by lazy { WeiboCommentRunner(db, weibo, ChatClient()) }
    val summaryRunner: SummaryRunner by lazy { SummaryRunner(db, ChatClient()) }
    val calls: CallController by lazy {
        CallController(db, apiSettings, CallRunner(db, ChatClient())) { cid -> ReplyService.start(this, cid) }
    }
    val backup: BackupRunner by lazy {
        BackupRunner(
            this,
            BackupExporter(this, db, apiSettings, themeSettings, wallet, desktop, fonts, tukey, weibo),
            BackupImporter(this, db, avatars, apiSettings, themeSettings, wallet, desktop, fonts, tukey, weibo)
        )
    }

    override fun onCreate() {
        super.onCreate()
        ErrorLog.install(this)
        ChatExtras.init(this)
        MemoryStore.get(this)
        ChatLookStore.get(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_WORKING, "正在回复", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_MESSAGE, "新消息", NotificationManager.IMPORTANCE_HIGH)
        )
        CoroutineScope(Dispatchers.IO).launch {
            repository.dropInterrupted()
            stickers.cleanOrphans()
        }
        // 上次发出去、对方还没回应就被关掉的好友申请，接着处理（和网页版一样）
        RelationStore.get(this).value.value.items
            .filterValues { it.status == Relation.PENDING_AI }
            .forEach { (cid, r) -> RelationFlow.apply(this, cid, r.reason) }
        BackgroundTicker(this).start()
        // 云备份的自动上传：软件开着的时候每分钟看一下到没到间隔
        CoroutineScope(Dispatchers.IO).launch {
            while (true) {
                delay(60_000)
                backup.autoUpload()
            }
        }
    }

    companion object {
        const val CHANNEL_WORKING = "working"
        const val CHANNEL_MESSAGE = "message"
    }
}
