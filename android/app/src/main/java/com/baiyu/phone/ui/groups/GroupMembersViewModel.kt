package com.baiyu.phone.ui.groups

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.domain.group.GroupAdminFlow
import com.baiyu.phone.domain.group.GroupOpKind
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 群成员管理：每个操作点完就直接生效并在聊天里留一条提示，权限规则都在 GroupAdminFlow。 */
class GroupMembersViewModel(app: BaiyuApp, private val cid: String) : ViewModel() {

    private val flow = GroupAdminFlow(app.db)

    val group = app.characters.observe(cid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val all = app.characters.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<CharacterEntity>())

    /** 操作没成功时要显示的提示。 */
    var notice by mutableStateOf<String?>(null)

    private fun run(block: suspend () -> Boolean) {
        viewModelScope.launch { if (!block()) notice = "你没有权限操作该成员，或者这次操作没有成功。" }
    }

    fun admin(id: String, on: Boolean) = run { flow.byUser(cid, GroupOpKind.ADMIN, id, on = on) }

    fun mute(id: String) = run { flow.byUser(cid, GroupOpKind.MUTE, id) }

    fun unmute(id: String) = run { flow.byUser(cid, GroupOpKind.UNMUTE, id) }

    fun title(id: String, text: String) = run { flow.byUser(cid, GroupOpKind.TITLE, id, text = text) }

    fun kick(id: String) = run { flow.byUser(cid, GroupOpKind.KICK, id) }

    fun transfer(id: String) = run { flow.byUser(cid, GroupOpKind.OWNER, id) }

    fun nick(id: String, text: String) = run { flow.setNick(cid, id, text) }

    fun myName(text: String) = run { flow.setMyName(cid, text) }

    fun add(ids: Set<String>) = run { flow.addMembers(cid, ids.toList()) }
}
