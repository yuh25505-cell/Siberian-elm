package com.baiyu.phone.ui.call

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.domain.call.CallPhase
import com.baiyu.phone.service.Sounds
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog

/**
 * 通话的界面总入口，盖在所有页面最上面：来电、呼叫中、通话中、缩小后的浮窗、呼叫失败的提示都从这里出来。
 * 通话结束后自动回到这场通话的聊天里（和网页版一样）。
 */
@Composable
fun CallHost(onOpenChat: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val calls = app.calls
    val state by calls.state.collectAsStateWithLifecycle()
    val invite by calls.invite.collectAsStateWithLifecycle()
    val notice by calls.notice.collectAsStateWithLifecycle()
    val all by app.characters.everyone().collectAsStateWithLifecycle(emptyList())
    val byId = remember(all) { all.associateBy { it.id } }
    val voices by remember { KkStore.get(app) }.monitors.collectAsStateWithLifecycle()

    var lastActive by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state) {
        val s = state
        if (s != null && s.phase == CallPhase.ACTIVE) {
            lastActive = s.cid
        } else if (s == null) {
            lastActive?.let { onOpenChat(it) }
            lastActive = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        state?.let { s ->
            val chat: CharacterEntity? = byId[s.cid]
            when {
                s.phase == CallPhase.OUTGOING -> OutgoingCall(s, chat, onCancel = calls::cancelOutgoing)
                s.minimized -> MinimizedCall(s, chat?.avatarPath.orEmpty(), onRestore = { calls.setMinimized(false) })
                else -> CallScreen(s, chat, byId, calls)
            }
            if (s.phase != CallPhase.OUTGOING) {
                // 没开“语音接入”时不给它任何台词，就不会念出来
                val speak = voices["voice"]?.optJSONObject("access")?.optBoolean(s.cid) == true
                CallVoice(
                    if (speak) s else s.copy(lines = emptyList()), chat?.visualCall == true, !s.minimized,
                    Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        if (state == null) {
            invite?.let { inv ->
                IncomingRingtone()
                IncomingCall(inv, byId[inv.cid], onAccept = calls::accept, onDecline = calls::decline)
            }
        }
        notice?.let { (title, text) ->
            AppleDialog(
                title = title,
                message = text,
                onDismiss = calls::dismissNotice,
                actions = listOf(AppleAction("好", AppleAction.Style.Bold, calls::dismissNotice))
            )
        }
    }
}

/** 来电界面在的时候响铃，接听或挂断就停。 */
@Composable
private fun IncomingRingtone() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val stop = Sounds.ring(context)
        onDispose { stop() }
    }
}
