package com.baiyu.phone.ui.look

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.ui.components.FramedAvatar
import com.baiyu.phone.ui.components.GroupedActionRow
import com.baiyu.phone.ui.components.GroupedList
import com.baiyu.phone.ui.components.GroupedValueRow
import com.baiyu.phone.ui.components.RowDivider
import com.baiyu.phone.ui.components.ScreenTopBar

/** 正在给谁挑头像框。 */
private data class Target(val key: String, val name: String, val avatar: String, val current: String)

/** 头像与头像框：整屏页面，单聊列出对方和我，群聊列出每个成员和我。 */
@Composable
fun AvatarLookDialog(cid: String, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            AvatarLookScreen(cid, onClose)
        }
    }
}

@Composable
private fun AvatarLookScreen(cid: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val store = LookStore.get(app)
    val looks by store.value.collectAsStateWithLifecycle()
    val people by produceState(emptyList<CharacterEntity>(), cid) {
        val chat = app.db.characterDao().get(cid)
        value = when {
            chat == null -> emptyList()
            chat.isGroup -> chat.members.split(",").mapNotNull { app.db.characterDao().get(it.trim()) }
            else -> listOf(chat)
        }
    }
    var target by remember { mutableStateOf<Target?>(null) }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val path = uri?.let { app.avatars.saveFromUri(it) }
        if (path != null) store.pick(LookStore.myAvatar(cid), path)
    }
    val myAvatar = looks.picks[LookStore.myAvatar(cid)].orEmpty()
    val myFrame = looks.picks[LookStore.myFrame(cid)].orEmpty()

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = "头像与头像框",
            trailing = {
                TextButton(onClick = onClose) { Text("完成", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
            }
        )
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            if (people.isNotEmpty()) {
                GroupedList {
                    people.forEachIndexed { i, p ->
                        if (i > 0) RowDivider()
                        val isMember = p.id != cid
                        val key = if (isMember) LookStore.memberFrame(cid, p.id) else LookStore.aiFrame(cid)
                        val frame = looks.picks[key]
                            ?: if (isMember) looks.picks[LookStore.aiFrame(p.id)].orEmpty() else ""
                        PersonRow(p.name, p.avatarPath, frame) {
                            target = Target(key, p.name, p.avatarPath, frame)
                        }
                    }
                }
            }
            GroupedList {
                PersonRow("我", myAvatar, myFrame) {
                    target = Target(LookStore.myFrame(cid), "我", myAvatar, myFrame)
                }
                RowDivider()
                GroupedValueRow("更换我的头像", "") { avatarPicker.launch("image/*") }
                if (myAvatar.isNotBlank()) {
                    RowDivider()
                    GroupedActionRow("恢复默认头像", destructive = true) { store.pick(LookStore.myAvatar(cid), "") }
                }
            }
        }
    }

    target?.let { t ->
        FramePickerDialog(
            avatar = t.avatar,
            name = t.name,
            current = t.current,
            onDone = { store.pick(t.key, it); target = null },
            onCancel = { target = null }
        )
    }
}

@Composable
private fun PersonRow(name: String, avatar: String, frame: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FramedAvatar(avatar, name, 48.dp, frame)
        Spacer(Modifier.width(14.dp))
        Text(name, fontSize = 17.sp, modifier = Modifier.weight(1f), maxLines = 1)
        Text("›", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
