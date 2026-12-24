package com.baiyu.phone.ui.chat

import androidx.compose.runtime.*
import com.baiyu.phone.ui.aurora.AuroraSetupDialog
import com.baiyu.phone.ui.components.AppleAction
import com.baiyu.phone.ui.components.AppleDialog
import com.baiyu.phone.ui.music.ListenPage

@Composable
fun AttachMenu(
    onPhoto: () -> Unit,
    onVoice: () -> Unit,
    onTransfer: () -> Unit,
    onPat: () -> Unit,
    onDismiss: () -> Unit,
    isGroup: Boolean = false,
    onRedPacket: () -> Unit = {},
    onPoll: () -> Unit = {},
    onCall: () -> Unit = {},
    onInvite: (() -> Unit)? = null
) {
    var tarot by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf(false) }
    var link by remember { mutableStateOf(false) }
    var npc by remember { mutableStateOf(false) }
    var listen by remember { mutableStateOf(false) }
    var location by remember { mutableStateOf(false) }
    var aurora by remember { mutableStateOf(false) }
    var waimai by remember { mutableStateOf(false) }
    var pet by remember { mutableStateOf(false) }
    var timeline by remember { mutableStateOf(false) }
    if (timeline) {
        TimelinePage(onClose = onDismiss)
        return
    }
    if (tarot) {
        TarotDialog(onClose = onDismiss)
        return
    }
    if (search) {
        ChatSearchDialog(onClose = onDismiss)
        return
    }
    if (link) {
        ShareLinkDialog(onClose = onDismiss)
        return
    }
    if (npc) {
        NpcPage(onClose = onDismiss)
        return
    }
    if (listen) {
        ListenPage(onClose = onDismiss)
        return
    }
    if (location) {
        LocationDialog(onClose = onDismiss)
        return
    }
    if (aurora) {
        AuroraSetupDialog(onClose = onDismiss)
        return
    }
    if (waimai) {
        WaimaiDialog(onClose = onDismiss)
        return
    }
    if (pet) {
        PetPage(onClose = onDismiss)
        return
    }
    val actions = buildList {
        add(AppleAction("照片", onClick = onPhoto))
        add(AppleAction("语音", onClick = onVoice))
        add(AppleAction("发送定位") { location = true })
        add(AppleAction("分享链接") { link = true })
        add(AppleAction("一起听") { listen = true })
        add(AppleAction("漫游共赏") { aurora = true })
        add(AppleAction("发起外卖请求") { waimai = true })
        if (isGroup) {
            add(AppleAction("红包", onClick = onRedPacket))
            add(AppleAction("投票", onClick = onPoll))
        } else {
            add(AppleAction("转账", onClick = onTransfer))
            add(AppleAction("拍一拍", onClick = onPat))
            add(AppleAction("我的宠物") { pet = true })
            if (onInvite != null) add(AppleAction("情侣空间邀请", onClick = onInvite))
            add(AppleAction("NPC") { npc = true })
        }
        add(AppleAction("塔罗占卜") { tarot = true })
        add(AppleAction("查找聊天记录") { search = true })
        add(AppleAction("时间轴/存档") { timeline = true })
        add(AppleAction(if (isGroup) "群视频通话" else "视频通话", onClick = onCall))
        add(AppleAction("取消", AppleAction.Style.Bold, onDismiss))
    }
    AppleDialog(title = "发送", onDismiss = onDismiss, actions = actions)
}
