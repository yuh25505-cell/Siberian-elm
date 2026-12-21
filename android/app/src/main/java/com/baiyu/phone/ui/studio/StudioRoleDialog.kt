package com.baiyu.phone.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.studio.StudioScript
import com.baiyu.phone.domain.studio.PlaySetup
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleChoiceDialog
import com.baiyu.phone.ui.components.AppleDialogFrame

private const val ME = "user"

/**
 * 开演前选角色：两个人物各选一个身份（我自己或某个角色），再选谁来扮演。
 * 一个人物选“我扮演”，另一个就自动变成“AI扮演”。
 */
@Composable
internal fun StudioRoleDialog(
    script: StudioScript,
    chars: List<CharacterEntity>,
    userName: String,
    userAvatar: String,
    onStart: (PlaySetup) -> Unit,
    onError: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var id1 by remember { mutableStateOf(ME) }
    var id2 by remember { mutableStateOf(chars.firstOrNull()?.id.orEmpty()) }
    var me1 by remember { mutableStateOf(true) }
    var picking by remember { mutableStateOf(0) }
    val options = listOf(ME to userName) + chars.map { it.id to it.name }

    fun nameOf(id: String) = if (id == ME) userName else chars.firstOrNull { it.id == id }?.name ?: "未知角色"

    fun start() {
        if (id2.isBlank()) return onError("还没有可用的AI角色，先去创建一个角色吧")
        if (id1 == id2) return onError("两个角色的身份不能是同一个人！")
        val userRole = if (me1) 1 else 2
        val aiRole = if (me1) 2 else 1
        val aiIdentityValue = if (aiRole == 1) id1 else id2
        val aiChatId = if (aiIdentityValue != ME) aiIdentityValue else if (userRole == 1) id2 else id1
        val aiChat = chars.firstOrNull { it.id == aiChatId } ?: return onError("找不到扮演的角色")
        val userIdentityValue = if (userRole == 1) id1 else id2
        onStart(
            PlaySetup(
                script = script,
                userRole = userRole,
                aiRole = aiRole,
                aiChatName = aiChat.name,
                aiCorePersona = aiChat.aiPersona,
                aiIdentity = if (aiRole == 1) script.char1 else script.char2,
                userIdentity = if (userRole == 1) script.char1 else script.char2,
                role1Name = nameOf(id1),
                role2Name = nameOf(id2),
                userAvatar = if (userIdentityValue != ME) chars.firstOrNull { it.id == userIdentityValue }?.avatarPath.orEmpty() else userAvatar,
                aiAvatar = aiChat.avatarPath,
            )
        )
    }

    AppleDialogFrame(
        onDismiss = onDismiss,
        actions = listOf(AppleAction("取消", onClick = onDismiss), AppleAction("开始演绎", AppleAction.Style.Bold) { start() }),
    ) {
        Text("选择身份和扮演者", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Column(
            Modifier.padding(top = 12.dp).heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            RoleBlock("人物1", script.char1, nameOf(id1), me1, { picking = 1 }) { me1 = it }
            RoleBlock("人物2", script.char2, nameOf(id2).takeIf { id2.isNotBlank() } ?: "没有可用的AI角色", !me1, { picking = 2 }) { me1 = !it }
        }
    }

    if (picking != 0) {
        AppleChoiceDialog(
            title = "人物$picking 的身份",
            options = options,
            selected = setOf(if (picking == 1) id1 else id2),
            multi = false,
            emptyText = "没有可选的身份",
            onConfirm = { sel ->
                sel.firstOrNull()?.let { if (picking == 1) id1 = it else id2 = it }
                picking = 0
            },
            onDismiss = { picking = 0 },
        )
    }
}

@Composable
private fun RoleBlock(title: String, desc: String, identity: String, mine: Boolean, onPick: () -> Unit, onMine: (Boolean) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, color = Amber, fontWeight = FontWeight.Bold)
        Text(desc.ifBlank { "暂无描述" }, fontSize = 14.sp, maxLines = 4)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("身份", fontSize = 14.sp, modifier = Modifier.padding(end = 8.dp))
            Text(
                "$identity ▾",
                color = Amber,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).clickable { onPick() },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Seg("我扮演", mine, Modifier.weight(1f)) { onMine(true) }
            Seg("AI扮演", !mine, Modifier.weight(1f)) { onMine(false) }
        }
    }
}

@Composable
private fun Seg(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(if (on) Amber else Amber.copy(alpha = 0.14f)).clickable { onClick() }.padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (on) Color.White else Amber, fontWeight = FontWeight.SemiBold)
    }
}
