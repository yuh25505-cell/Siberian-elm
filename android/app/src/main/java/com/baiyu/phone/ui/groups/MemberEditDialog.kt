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
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.components.Avatar
import com.baiyu.phone.ui.components.MoeButton
import com.baiyu.phone.ui.components.WebField
import com.baiyu.phone.ui.components.WebLabel
import com.baiyu.phone.ui.components.WebModal
import com.baiyu.phone.ui.components.WebModalButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 网页版的“编辑群成员”弹窗。只用于群里单独建的成员，改了不会影响好友。 */
@Composable
internal fun MemberEditDialog(member: CharacterEntity, takenNames: Set<String>, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val scope = rememberCoroutineScope()
    var name by remember(member.id) { mutableStateOf(member.name) }
    var persona by remember(member.id) { mutableStateOf(member.aiPersona) }
    var avatar by remember(member.id) { mutableStateOf(member.avatarPath) }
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
            warning = "名字不能为空"
            return
        }
        if (newName != member.name && newName in takenNames) {
            warning = "群内已存在名为“$newName”的成员"
            return
        }
        val newAvatar = avatar
        val newPersona = persona.trim()
        picked.filter { it != newAvatar }.forEach { app.avatars.delete(it) }
        CoroutineScope(Dispatchers.IO).launch {
            val dao = app.db.characterDao()
            dao.editMember(member.id, newName, newPersona)
            if (newAvatar != member.avatarPath) {
                dao.setAvatar(member.id, newAvatar)
                // 旧头像没有别人在用才删掉
                if (member.avatarPath.isNotBlank() && dao.listAll().none { it.avatarPath == member.avatarPath }) {
                    app.avatars.delete(member.avatarPath)
                }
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
            WebLabel("名字")
            WebField(name, { name = it }, "")
            WebLabel("人设", Modifier.padding(top = 20.dp))
            WebField(persona, { persona = it }, "", lines = 4)
            WebLabel("头像", Modifier.padding(top = 20.dp))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(
                    path = avatar,
                    name = name,
                    size = 72.dp,
                    modifier = Modifier.clickable { picker.launch("image/*") }
                )
                MoeButton("上传头像") { picker.launch("image/*") }
            }
        }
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
