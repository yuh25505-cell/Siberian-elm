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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baiyu.phone.BaiyuApp
import coil.compose.AsyncImage
import com.baiyu.phone.data.weibo.WeiboRole
import com.baiyu.phone.ui.components.AppleInputDialog
import com.baiyu.phone.ui.components.Avatar
import java.io.File

/** 某个角色的微博主页：居中的名片，下面是它发过的微博。 */
@Composable
internal fun WeiboRoleHome(charId: String, charName: String, charAvatar: String, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val state by app.weibo.value.collectAsStateWithLifecycle()
    val role = state.roles[charId] ?: WeiboRole()
    val name = role.nickname.ifBlank { charName }
    var editing by remember { mutableStateOf(false) }
    var counting by remember { mutableStateOf<Boolean?>(null) }
    var inbox by rememberSaveable { mutableStateOf(false) }
    var notice by remember { mutableStateOf<WeiboNotice?>(null) }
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
            Box(Modifier.fillMaxWidth()) {
                if (role.background.isNotBlank()) {
                    AsyncImage(
                        model = File(role.background),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(150.dp),
                    )
                }
                Text(
                    "‹",
                    color = if (role.background.isBlank()) WeiboAccent else Color.White,
                    fontSize = 32.sp,
                    modifier = Modifier.align(Alignment.TopStart).clickable { onBack() }.padding(horizontal = 18.dp),
                )
            }
            WeiboBigAvatar(charId, role.avatar.ifBlank { charAvatar }, name, 88.dp)
            Text(name, color = main, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(role.profession.ifBlank { "职业未设定" }, color = sub)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Text("${role.followingCount.ifBlank { "0" }} 关注", color = main, modifier = Modifier.clickable { counting = false })
                Text("${state.posts.count { it.authorId == charId }} 微博", color = main)
                Text("${role.fansCount.ifBlank { "0" }} 粉丝", color = main, modifier = Modifier.clickable { counting = true })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pill("编辑资料") { editing = true }
                pill("粉丝私信") { inbox = true }
            }
        }
    }

    if (editing) {
        WeiboRoleEditor(
            charId, charName, charAvatar,
            onSaved = { notice = WeiboNotice("角色微博资料已保存！") },
        ) { editing = false }
    }
    counting?.let { fans ->
        AppleInputDialog(
            title = if (fans) "编辑粉丝数" else "编辑关注数",
            initial = if (fans) role.fansCount else role.followingCount,
            confirmText = "完成",
            allowBlank = true,
            onConfirm = {
                val n = it.trim()
                app.weibo.setRole(charId, if (fans) role.copy(fansCount = n) else role.copy(followingCount = n))
                counting = null
            },
            onDismiss = { counting = null },
        )
    }
    notice?.let { WeiboNoticeDialog(it) { notice = null } }
}

/** 居中弹窗：改角色的微博昵称、头像、背景图、职业、指令。 */
@Composable
private fun WeiboRoleEditor(
    charId: String,
    charName: String,
    charAvatar: String,
    onSaved: () -> Unit,
    onClose: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as BaiyuApp
    val role = app.weibo.value.value.roles[charId] ?: WeiboRole()
    var picked by remember { mutableStateOf("") }
    var cover by remember { mutableStateOf("") }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val path = uri?.let { app.avatars.saveFromUri(it) } ?: return@rememberLauncherForActivityResult
        if (cover.isNotEmpty()) app.avatars.delete(cover)
        cover = path
    }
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
            if (cover.isNotEmpty()) app.avatars.delete(cover)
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
            Text(
                if (cover.isBlank()) "更换背景图" else "已选新背景图",
                color = WeiboAccent,
                modifier = Modifier.clickable {
                    coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }.padding(vertical = 4.dp),
            )
        },
    ) { v ->
        app.weibo.setRole(
            charId,
            role.copy(
                nickname = v[0].trim(),
                avatar = picked.ifBlank { role.avatar },
                profession = v[1].trim(),
                instruction = v[2].trim(),
                background = cover.ifBlank { role.background },
            ),
        )
        onSaved()
        onClose()
    }
}
