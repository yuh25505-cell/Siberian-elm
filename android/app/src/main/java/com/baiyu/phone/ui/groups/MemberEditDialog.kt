package com.baiyu.phone.ui.groups

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.settings.LookStore
import com.baiyu.phone.domain.group.GroupMeta
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.FramedAvatar
import com.baiyu.phone.ui.components.MoeButton
import com.baiyu.phone.ui.components.WebField
import com.baiyu.phone.ui.components.WebLabel
import com.baiyu.phone.ui.components.WebModal
import com.baiyu.phone.ui.components.WebModalButton
import com.baiyu.phone.ui.look.FramePickerDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 好友在某个群里单独用的头像，存在外观设置里，备份会带上图片。 */
internal fun memberAvatarKey(gid: String, mid: String) = "memberAvatar:$gid:$mid"

/**
 * 网页版的“编辑群成员”弹窗。
 * 群里单独建的成员直接改他自己；好友只改他在这个群里的群昵称、人设和头像，不影响私聊。
 */
@Composable
internal fun MemberEditDialog(
    groupId: String,
    meta: GroupMeta,
    member: CharacterEntity,
    isNpc: Boolean,
    takenNames: Set<String>,
    onClose: () -> Unit
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    val store = LookStore.get(app)
    val looks by store.value.collectAsStateWithLifecycle()
    val avatarKey = memberAvatarKey(groupId, member.id)
    val frameKey = LookStore.memberFrame(groupId, member.id)
    val startName = if (isNpc) member.name else meta.nick(member.id, member.name)
    val startPersona = if (isNpc) member.aiPersona else meta.persona(member.id) ?: member.aiPersona
    val startAvatar = remember(member.id) {
        looks.picks[avatarKey]?.takeIf { it.isNotBlank() } ?: member.avatarPath
    }
    val startFrame = remember(member.id) {
        looks.picks[frameKey] ?: looks.picks[LookStore.aiFrame(member.id)].orEmpty()
    }
    var name by remember(member.id) { mutableStateOf(startName) }
    var persona by remember(member.id) { mutableStateOf(startPersona) }
    var avatar by remember(member.id) { mutableStateOf(startAvatar) }
    var frame by remember(member.id) { mutableStateOf(startFrame) }
    var pickingFrame by remember { mutableStateOf(false) }
    var warning by remember { mutableStateOf<String?>(null) }
    val picked = remember { ArrayList<String>() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val path = withContext(Dispatchers.IO) { app.avatars.saveFromUri(uri) } ?: return@launch
            picked.add(path)
            avatar = path
        }
    }

    fun cancel() {
        picked.forEach { app.avatars.delete(it) }
        onClose()
    }

    fun save() {
        val newName = name.trim()
        if (newName.isEmpty()) {
            warning = if (isNpc) "名字不能为空" else "群昵称不能为空！"
            return
        }
        if (isNpc && newName != member.name && newName in takenNames) {
            warning = "群内已存在名为“$newName”的成员"
            return
        }
        val newAvatar = avatar
        val newPersona = persona.trim()
        picked.filter { it != newAvatar }.forEach { app.avatars.delete(it) }
        if (frame != startFrame) store.pick(frameKey, frame)
        if (!isNpc && newAvatar != startAvatar) {
            store.pick(avatarKey, if (newAvatar == member.avatarPath) "" else newAvatar)
        }
        CoroutineScope(Dispatchers.IO).launch {
            val dao = app.db.characterDao()
            if (isNpc) {
                dao.editMember(member.id, newName, newPersona)
                if (newAvatar != member.avatarPath) {
                    dao.setAvatar(member.id, newAvatar)
                    // 旧头像没有别人在用才删掉
                    if (member.avatarPath.isNotBlank() && dao.listAll().none { it.avatarPath == member.avatarPath }) {
                        app.avatars.delete(member.avatarPath)
                    }
                }
            } else {
                val group = dao.get(groupId) ?: return@launch
                val next = GroupMeta.decode(group.groupMeta)
                    .withNick(member.id, if (newName == member.name) "" else newName)
                    .withPersona(member.id, if (newPersona == member.aiPersona.trim()) "" else newPersona)
                dao.setGroupMeta(groupId, next.encode())
            }
        }
        onClose()
    }

    WebModal(
        title = "编辑群成员",
        onDismiss = { cancel() },
        dismissOnOutside = false,
        footer = {
            WebModalButton("取消", false, Modifier.weight(1f)) { cancel() }
            WebModalButton("保存", true, Modifier.weight(1f)) { save() }
        }
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(15.dp)) {
            WebLabel(if (isNpc) "名字" else "群昵称")
            WebField(name, { name = it }, "")
            WebLabel("人设", Modifier.padding(top = 20.dp))
            WebField(persona, { persona = it }, "", lines = 4)
            WebLabel("头像", Modifier.padding(top = 20.dp))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                FramedAvatar(avatar, name, 72.dp, frame, Modifier.clickable { picker.launch("image/*") })
                MoeButton("上传头像") { picker.launch("image/*") }
                MoeButton("更换头像框") { pickingFrame = true }
            }
        }
    }

    if (pickingFrame) {
        FramePickerDialog(
            avatar = avatar,
            name = name,
            current = frame,
            onDone = { frame = it; pickingFrame = false },
            onCancel = { pickingFrame = false }
        )
    }

    warning?.let { text ->
        AppleDialog(
            title = "提示",
            message = text,
            onDismiss = { warning = null },
            actions = listOf(AppleAction("好", AppleAction.Style.Bold) { warning = null })
        )
    }
}
