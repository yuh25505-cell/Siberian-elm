package com.baiyu.phone

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.baiyu.phone.data.AppDatabase

class BaiyuApp : Application() {

    val db: AppDatabase by lazy { AppDatabase.build(this) }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_WORKING, "正在回复", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_MESSAGE, "新消息", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    companion object {
        const val CHANNEL_WORKING = "working"
        const val CHANNEL_MESSAGE = "message"
    }
}
