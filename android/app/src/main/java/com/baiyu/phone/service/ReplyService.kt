package com.baiyu.phone.service

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.MainActivity
import com.baiyu.phone.data.MessageEntity
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.UUID

class ReplyService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = ChatClient()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val cid = intent?.getStringExtra(EXTRA_CONVERSATION) ?: return stopNow()
        val url = intent.getStringExtra(EXTRA_URL) ?: return stopNow()
        val key = intent.getStringExtra(EXTRA_KEY) ?: return stopNow()
        val model = intent.getStringExtra(EXTRA_MODEL) ?: return stopNow()

        ServiceCompat.startForeground(
            this, 1, working(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )

        scope.launch {
            val dao = (application as BaiyuApp).db.chatDao()
            val history = dao.page(cid, 40, 0).reversed().map { it.role to it.content }
            val reply = StringBuilder()
            try {
                client.stream(url, key, model, history).collect { reply.append(it) }
                dao.saveMessage(
                    MessageEntity(UUID.randomUUID().toString(), cid, "assistant", reply.toString(), System.currentTimeMillis())
                )
                notifyDone(reply.toString())
            } catch (e: Exception) {
                notifyDone("回复失败：" + (e.message ?: "网络出错"))
            } finally {
                stopSelf(startId)
            }
        }
        return START_NOT_STICKY
    }

    private fun stopNow(): Int {
        stopSelf()
        return START_NOT_STICKY
    }

    private fun working() = NotificationCompat.Builder(this, BaiyuApp.CHANNEL_WORKING)
        .setSmallIcon(android.R.drawable.stat_notify_sync)
        .setContentTitle("白榆")
        .setContentText("正在等对方回复…")
        .setOngoing(true)
        .build()

    private fun notifyDone(text: String) {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, BaiyuApp.CHANNEL_MESSAGE)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("白榆")
            .setContentText(text.take(80))
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.take(400)))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(this).notify(System.currentTimeMillis().toInt(), n)
        } catch (_: SecurityException) {
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_CONVERSATION = "cid"
        const val EXTRA_URL = "url"
        const val EXTRA_KEY = "key"
        const val EXTRA_MODEL = "model"
    }
}
