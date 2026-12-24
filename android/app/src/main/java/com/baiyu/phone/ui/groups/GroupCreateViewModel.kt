package com.baiyu.phone.ui.groups

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.domain.group.NpcMembers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 建群：从已有角色和 NPC 里挑成员（群不能当成员），至少 2 个，和网页版一样。 */
class GroupCreateViewModel(private val app: BaiyuApp) : ViewModel() {

    private fun pool(list: List<CharacterEntity>) =
        list.filter { !it.isGroup } + NpcMembers.options(list, emptyList())

    val candidates = app.characters.all()
        .map { pool(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 已选的成员编号，按点选的先后排。 */
    var picked by mutableStateOf<List<String>>(emptyList())
        private set

    fun toggle(id: String) {
        picked = if (id in picked) picked - id else picked + id
    }

    fun create(name: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val all = pool(app.characters.all().first())
            val chosen = picked.mapNotNull { id -> all.firstOrNull { it.id == id } }
            if (chosen.size < 2) return@launch
            val members = chosen.map { NpcMembers.join(it, app.db.characterDao(), app.avatars) }
            onDone(app.repository.createGroup(name.trim(), members.map { it.id to it.name }))
        }
    }
}
