package com.baiyu.phone.ui.chat

import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.baiyu.phone.ui.groups.memberAvatarKey

/** 气泡旁边的头像（带头像框）。speaker 不为空表示群聊里的成员。模板里这一边没写头像就不画。 */
@Composable
fun BubbleAvatar(m: MessageEntity, speaker: Speaker?, myName: String, modifier: Modifier = Modifier) {
    val template = LocalPageTemplate.current
    val side = if (m.role == "user") template.mine else template.other
    if (!side.showAvatar) return
    val app = LocalContext.current.applicationContext as BaiyuApp
    val looks by LookStore.get(app).value.collectAsStateWithLifecycle()
    val cid = m.characterId
    val style = side.avatar
    val size = (style.size ?: 38).dp
    val shape = style.radius?.let { RoundedCornerShape(it.dp) } ?: RoundedCornerShape(percent = 20)
    when {
        m.role == "user" -> FramedAvatar(
            looks.picks[LookStore.myAvatar(cid)].orEmpty(), myName, size,
            looks.picks[LookStore.myFrame(cid)].orEmpty(), modifier, shape
        )
        speaker != null -> FramedAvatar(
            looks.picks[memberAvatarKey(cid, speaker.id)]?.takeIf { it.isNotBlank() } ?: speaker.avatarPath,
            speaker.name, size,
            looks.picks[LookStore.memberFrame(cid, speaker.id)]
                ?: looks.picks[LookStore.aiFrame(speaker.id)].orEmpty(),
            modifier, shape
        )
        else -> {
            val flow = remember(cid) { app.db.characterDao().observe(cid) }
            val c by flow.collectAsStateWithLifecycle(initialValue = null)
            FramedAvatar(
                c?.avatarPath.orEmpty(), c?.name.orEmpty(), size,
                looks.picks[LookStore.aiFrame(cid)].orEmpty(), modifier, shape
            )
        }
    }
}
