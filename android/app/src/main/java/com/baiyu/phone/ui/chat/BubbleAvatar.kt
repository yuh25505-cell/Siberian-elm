package com.baiyu.phone.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.FramedAvatar

/** 气泡旁边的头像（带头像框）。speaker 不为空表示群聊里的成员。 */
@Composable
fun BubbleAvatar(m: MessageEntity, speaker: Speaker?, myName: String, modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val looks by LookStore.get(app).value.collectAsStateWithLifecycle()
    val cid = m.characterId
    when {
        m.role == "user" -> FramedAvatar(
            looks.picks[LookStore.myAvatar(cid)].orEmpty(), myName, 36.dp,
            looks.picks[LookStore.myFrame(cid)].orEmpty(), modifier
        )
        speaker != null -> FramedAvatar(
            speaker.avatarPath, speaker.name, 36.dp,
            looks.picks[LookStore.memberFrame(cid, speaker.id)]
                ?: looks.picks[LookStore.aiFrame(speaker.id)].orEmpty(),
            modifier
        )
        else -> {
            val flow = remember(cid) { app.db.characterDao().observe(cid) }
            val c by flow.collectAsStateWithLifecycle(initialValue = null)
            FramedAvatar(
                c?.avatarPath.orEmpty(), c?.name.orEmpty(), 36.dp,
                looks.picks[LookStore.aiFrame(cid)].orEmpty(), modifier
            )
        }
    }
}
