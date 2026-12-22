package com.baiyu.phone.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.MainActivity

/** 番茄钟到点提醒：离开应用或锁屏时也能收到通知。 */
object PomodoroAlarm {
    private const val TASK = "task"
    private const val ID = 7301

    /** 到点时顺便做的事（停掉背景音乐）。 */
    var onRing: (() -> Unit)? = null

    fun schedule(ctx: Context, afterMillis: Long, task: String) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val at = SystemClock.elapsedRealtime() + afterMillis
        val intent = pending(ctx, task)
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, intent)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, intent)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, intent)
        }
    }

    fun cancel(ctx: Context) {
        ctx.getSystemService(AlarmManager::class.java)?.cancel(pending(ctx, ""))
    }

    private fun pending(ctx: Context, task: String): PendingIntent = PendingIntent.getBroadcast(
        ctx, ID, Intent(ctx, PomodoroReceiver::class.java).putExtra(TASK, task),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    fun notify(ctx: Context, intent: Intent) {
        onRing?.invoke()
        val open = PendingIntent.getActivity(
            ctx, ID,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, BaiyuApp.CHANNEL_MESSAGE)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("专注完成")
            .setContentText(intent.getStringExtra(TASK).orEmpty())
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(ID, n)
        } catch (_: SecurityException) {
        }
    }
}

class PomodoroReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = PomodoroAlarm.notify(context, intent)
}
