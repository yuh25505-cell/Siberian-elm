package com.baiyu.phone.ui.groups

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 群设定：改群名、群头像、成员（至少 2 个）、我在群里的名字和设定、记忆条数；也可以删群。 */
class GroupEditViewModel(private val app: BaiyuApp, private val id: String) : ViewModel() {

    var name by mutableStateOf("")
    var avatarPath by mutableStateOf("")
    var memberIds by mutableStateOf<List<String>>(emptyList())
    var myName by mutableStateOf("我")
    var myPersona by mutableStateOf("")
    var maxMemory by mutableStateOf("10")

    var loaded by mutableStateOf(false)
        private set

    private var original: CharacterEntity? = null
    private var finished = false

    /** 能当成员的角色（不含群）。 */
    val candidates = app.characters.all()
        .map { list -> list.filter { !it.isGroup } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            app.characters.get(id)?.let { c ->
                original = c
                name = c.name
                avatarPath = c.avatarPath
                memberIds = c.members.split(',').filter { it.isNotBlank() }
                myName = c.myName.ifBlank { "我" }
                myPersona = c.myPersona
                maxMemory = c.maxMemory.toString()
            }
            loaded = true
        }
    }

    /** 在弹窗里改完成员：原来还在的保持原顺序，新加的排在后面。 */
    fun setMembers(picked: Set<String>) {
        memberIds = memberIds.filter { it in picked } + picked.filter { it !in memberIds }
    }

    fun pickAvatar(uri: Uri) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) { app.avatars.saveFromUri(uri) } ?: return@launch
            if (avatarPath != original?.avatarPath.orEmpty()) app.avatars.delete(avatarPath)
            avatarPath = path
        }
    }

    /** 成员里已经被删掉的角色会自动清掉；清完不足 2 个就不保存，调用 onTooFew。 */
    fun save(onDone: () -> Unit, onTooFew: () -> Unit) {
        val base = original ?: return
        if (!loaded) return
        viewModelScope.launch {
            val alive = app.characters.all().first().filter { !it.isGroup }.map { it.id }.toSet()
            val ids = memberIds.filter { it in alive }
            if (ids.size < 2) {
                onTooFew()
                return@launch
            }
            val entity = base.copy(
                name = name.trim().ifBlank { "我们的群聊" },
                avatarPath = avatarPath,
                members = ids.joinToString(","),
                myName = myName.trim().ifBlank { "我" },
                myPersona = myPersona.trim(),
                maxMemory = maxMemory.trim().toIntOrNull()?.coerceIn(1, 500) ?: 10
            )
            app.characters.save(entity)
            val oldAvatar = base.avatarPath
            if (oldAvatar.isNotBlank() && oldAvatar != avatarPath) app.avatars.delete(oldAvatar)
            finished = true
            onDone()
        }
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            if (avatarPath != original?.avatarPath.orEmpty()) app.avatars.delete(avatarPath)
            finished = true
            app.characters.delete(id)
            onDone()
        }
    }

    override fun onCleared() {
        if (!finished && avatarPath != original?.avatarPath.orEmpty()) app.avatars.delete(avatarPath)
        super.onCleared()
    }
}
