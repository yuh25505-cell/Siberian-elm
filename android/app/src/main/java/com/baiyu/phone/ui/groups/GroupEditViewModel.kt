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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 群设定：改群名、群头像、我在群里的名字和设定、记忆条数、回复条数区间；也可以删群。
 * 成员的增减和群管理都在“群成员”页里直接生效，这里保存时只改上面这几项。
 */
class GroupEditViewModel(private val app: BaiyuApp, private val id: String) : ViewModel() {

    var name by mutableStateOf("")
    var avatarPath by mutableStateOf("")
    var myName by mutableStateOf("我")
    var myPersona by mutableStateOf("")
    var maxMemory by mutableStateOf("10")
    var replyMin by mutableStateOf("2")
    var replyMax by mutableStateOf("5")

    var loaded by mutableStateOf(false)
        private set

    private var original: CharacterEntity? = null
    private var finished = false

    /** 群里现在有几个成员（不含我自己）。 */
    val memberCount = app.characters.observe(id)
        .map { c -> c?.members?.split(',')?.count { it.isNotBlank() } ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        viewModelScope.launch {
            app.characters.get(id)?.let { c ->
                original = c
                name = c.name
                avatarPath = c.avatarPath
                myName = c.myName.ifBlank { "我" }
                myPersona = c.myPersona
                maxMemory = c.maxMemory.toString()
                replyMin = c.replyMin.toString()
                replyMax = c.replyMax.toString()
            }
            loaded = true
        }
    }

    fun pickAvatar(uri: Uri) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) { app.avatars.saveFromUri(uri) } ?: return@launch
            if (avatarPath != original?.avatarPath.orEmpty()) app.avatars.delete(avatarPath)
            avatarPath = path
        }
    }

    /** 保存时重新读一遍群的最新状态，成员和群管理信息（可能刚在“群成员”页改过）不会被盖掉。 */
    fun save(onDone: () -> Unit) {
        if (!loaded) return
        viewModelScope.launch {
            val base = app.characters.get(id) ?: return@launch
            val low = replyMin.trim().toIntOrNull()?.coerceIn(1, 50) ?: 1
            val high = replyMax.trim().toIntOrNull()?.coerceIn(1, 50) ?: 5
            val entity = base.copy(
                name = name.trim().ifBlank { "我们的群聊" },
                avatarPath = avatarPath,
                myName = myName.trim().ifBlank { "我" },
                myPersona = myPersona.trim(),
                maxMemory = maxMemory.trim().toIntOrNull()?.coerceIn(1, 500) ?: 10,
                replyMin = minOf(low, high),
                replyMax = maxOf(low, high)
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
