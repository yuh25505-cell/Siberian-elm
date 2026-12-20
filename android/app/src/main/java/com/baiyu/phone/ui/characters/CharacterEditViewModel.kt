package com.baiyu.phone.ui.characters

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.NEW_ID
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CharacterEditViewModel(private val app: BaiyuApp, private val id: String) : ViewModel() {

    val isNew = id == NEW_ID

    var name by mutableStateOf("")
    var aiPersona by mutableStateOf("")
    var myName by mutableStateOf("")
    var myPersona by mutableStateOf("")
    var maxMemory by mutableStateOf("20")
    var linkedIds by mutableStateOf<Set<String>>(emptySet())
    var avatarPath by mutableStateOf("")

    var loaded by mutableStateOf(isNew)
        private set

    private var original: CharacterEntity? = null
    private var finished = false

    val books = app.worldBooks.books()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        if (!isNew) {
            viewModelScope.launch {
                app.characters.get(id)?.let { c ->
                    original = c
                    name = c.name
                    aiPersona = c.aiPersona
                    myName = c.myName
                    myPersona = c.myPersona
                    maxMemory = c.maxMemory.toString()
                    linkedIds = c.linkedWorldBookIds.split(',').filter { it.isNotBlank() }.toSet()
                    avatarPath = c.avatarPath
                }
                loaded = true
            }
        }
    }

    fun pickAvatar(uri: Uri) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) { app.avatars.saveFromUri(uri) } ?: return@launch
            if (avatarPath != original?.avatarPath.orEmpty()) app.avatars.delete(avatarPath)
            avatarPath = path
        }
    }

    fun save(onDone: () -> Unit) {
        if (!loaded) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val base = original ?: CharacterEntity(id = newId(), name = "", updatedAt = now, createdAt = now)
            val entity = base.copy(
                name = name.trim().ifBlank { "未命名" },
                avatarPath = avatarPath,
                aiPersona = aiPersona.trim(),
                myName = myName.trim(),
                myPersona = myPersona.trim(),
                maxMemory = maxMemory.trim().toIntOrNull()?.coerceIn(1, 500) ?: 20,
                linkedWorldBookIds = linkedIds.joinToString(",")
            )
            app.characters.save(entity)
            val oldAvatar = original?.avatarPath.orEmpty()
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
