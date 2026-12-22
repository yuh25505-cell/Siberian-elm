package com.baiyu.phone.ui.weibo

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.weibo.WeiboRole
import com.baiyu.phone.ui.components.Avatar

/** 某个角色的微博主页：居中的名片，下面是它发过的微博。 */
@Composable
internal fun WeiboRoleHome(charId: String, charName: String, charAvatar: String, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val state by app.weibo.value.collectAsStateWithLifecycle()
    val role = state.roles[charId] ?: WeiboRole()
    val name = role.nickname.ifBlank { charName }
    var editing by remember { mutableStateOf(false) }
    var inbox by rememberSaveable { mutableStateOf(false) }
    val main = MaterialTheme.colorScheme.onBackground
    val sub = MaterialTheme.colorScheme.onSurfaceVariant

    if (inbox) {
        WeiboRoleDm(charId, name, role.avatar.ifBlank { charAvatar }) { inbox = false }
        return
    }

    @Composable
    fun pill(label: String, onClick: () -> Unit) = Text(
        label,
        color = WeiboAccent,
        modifier = Modifier.clickable { onClick() }
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(18.dp))
            .padding(horizontal = 20.dp, vertical = 8.dp),
    )

    WeiboPostList(state.posts.filter { it.authorId == charId }) {
        Column(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).statusBarsPadding()
                .padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "‹",
                color = WeiboAccent,
                fontSize = 32.sp,
                modifier = Modifier.align(Alignment.Start).clickable { onBack() }.padding(horizontal = 18.dp),
            )
            WeiboBigAvatar(charId, role.avatar.ifBlank { charAvatar }, name, 88.dp)
            Text(name, color = main, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (role.profession.isNotBlank()) Text(role.profession, color = sub)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pill("编辑资料") { editing = true }
                pill("粉丝私信") { inbox = true }
            }
        }
    }

    if (editing) WeiboRoleEditor(charId, charName, charAvatar) { editing = false }
}

/** 居中弹窗：改角色的微博昵称、头像、职业、指令。 */
@Composable
private fun WeiboRoleEditor(charId: String, charName: String, charAvatar: String, onClose: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val role = app.weibo.value.value.roles[charId] ?: WeiboRole()
    var picked by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val path = uri?.let { app.avatars.saveFromUri(it) } ?: return@rememberLauncherForActivityResult
        if (picked.isNotEmpty()) app.avatars.delete(picked)
        picked = path
    }
    WeiboFieldsDialog(
        "微博资料",
        listOf("昵称" to role.nickname.ifBlank { charName }, "职业" to role.profession, "微博指令" to role.instruction),
        onDismiss = {
            if (picked.isNotEmpty()) app.avatars.delete(picked)
            onClose()
        },
        extra = {
            Row(
                Modifier.fillMaxWidth().clickable {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(picked.ifBlank { role.avatar.ifBlank { charAvatar } }, charName, 44.dp)
                Text("更换头像", color = WeiboAccent, modifier = Modifier.padding(start = 12.dp))
            }
        },
    ) { v ->
        app.weibo.setRole(charId, WeiboRole(v[0].trim(), picked.ifBlank { role.avatar }, v[1].trim(), v[2].trim()))
        onClose()
    }
}
