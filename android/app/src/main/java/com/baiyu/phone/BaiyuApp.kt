package com.baiyu.phone

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.repo.ChatRepository
import com.baiyu.phone.data.settings.ApiSettingsStore
import com.baiyu.phone.data.settings.ThemeSettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BaiyuApp : Application() {

    val db: AppDatabase by lazy { AppDatabase.build(this) }
    val repository: ChatRepository by lazy { ChatRepository(db) }
    val apiSettings: ApiSettingsStore by lazy { ApiSettingsStore(this) }
    val themeSettings: ThemeSettingsStore by lazy { ThemeSettingsStore(this) }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_WORKING, "正在回复", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_MESSAGE, "新消息", NotificationManager.IMPORTANCE_HIGH)
        )
        CoroutineScope(Dispatchers.IO).launch { repository.markInterruptedAsFailed() }
    }

    companion object {
        const val CHANNEL_WORKING = "working"
        const val CHANNEL_MESSAGE = "message"
    }
}
