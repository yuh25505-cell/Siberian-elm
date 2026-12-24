package com.baiyu.phone.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.MainActivity

/** 只负责通知的样子：回复中的常驻通知、回复完的消息通知。声音由 Sounds 自己放，所以消息通知本身不出声。 */
class ReplyNotifier(private val ctx: Context) {

    init {
        val channel = NotificationChannel(CHANNEL_CHAT, "聊天消息", NotificationManager.IMPORTANCE_HIGH)
        channel.setSound(null, null)
        channel.enableVibration(true)
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun working(): Notification =
        NotificationCompat.Builder(ctx, BaiyuApp.CHANNEL_WORKING)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("白榆")
            .setContentText("正在回复…")
            .setOngoing(true)
            .build()

    fun done(cid: String, title: String, text: String) {
        val open = PendingIntent.getActivity(
            ctx,
            cid.hashCode(),
            Intent(ctx, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_CHAT, cid)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL_CHAT)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title)
            .setContentText(text.take(80))
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.take(400)))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(cid.hashCode(), n)
        } catch (_: SecurityException) {
        }
    }

    /** 设置页的“通知测试”：发一条普通消息通知，发出去了返回 true。 */
    fun test(): Boolean {
        val n = NotificationCompat.Builder(ctx, CHANNEL_CHAT)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("白榆")
            .setContentText("通知正常")
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(ctx).notify(TEST_ID, n)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private companion object {
        const val CHANNEL_CHAT = "message_quiet"
        const val TEST_ID = 5054
    }
}
