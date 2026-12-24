package com.baiyu.phone.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.AppState
import com.baiyu.phone.domain.NaiDraw
import com.baiyu.phone.domain.ReplyRunner
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/** 只管“让回复在后台活着”：启动、停止、结束后通知，具体怎么回复交给 ReplyRunner，回复完再检查要不要总结。 */
class ReplyService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()
    private lateinit var runner: ReplyRunner
    private lateinit var notifier: ReplyNotifier

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as BaiyuApp
        runner = ReplyRunner(app.db, ChatClient(), app.wallet, NaiDraw(app)) { cid, requester, joins ->
            app.calls.onAiCall(cid, requester, joins)
        }
        notifier = ReplyNotifier(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, notifier.working(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )
        val cid = intent?.getStringExtra(EXTRA_CID)
        if (cid == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (intent.getBooleanExtra(EXTRA_STOP, false)) {
            jobs[cid]?.cancel()
            if (jobs.isEmpty()) stopSelf(startId)
            return START_NOT_STICKY
        }

        val app = application as BaiyuApp
        val config = app.apiSettings.config.value
        jobs.remove(cid)?.cancel()
        val job = scope.launch {
            val result = runner.run(cid, config) ?: return@launch
            // 后台行动的提示只用这一次，免得以后聊天时AI还照着做
            app.db.messageDao().delete("bg_$cid")
            Sounds.message(app)
            if (AppState.openChatId != cid) {
                val dao = app.db.characterDao()
                notifier.done(cid, dao.get(cid)?.name ?: "白榆", result)
                dao.addUnread(cid)
            }
            app.summaryRunner.checkAfterReply(cid, config)
        }
        jobs[cid] = job
        job.invokeOnCompletion {
            jobs.remove(cid, job)
            if (jobs.isEmpty()) stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 1
        private const val EXTRA_CID = "cid"
        private const val EXTRA_STOP = "stop"

        fun start(ctx: Context, cid: String) {
            ContextCompat.startForegroundService(
                ctx, Intent(ctx, ReplyService::class.java).putExtra(EXTRA_CID, cid)
            )
        }

        fun stop(ctx: Context, cid: String) {
            ContextCompat.startForegroundService(
                ctx,
                Intent(ctx, ReplyService::class.java)
                    .putExtra(EXTRA_CID, cid)
                    .putExtra(EXTRA_STOP, true)
            )
        }
    }
}
