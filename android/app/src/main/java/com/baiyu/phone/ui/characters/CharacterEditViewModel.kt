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
import com.baiyu.phone.data.entity.DEFAULT_SUMMARY_PROMPT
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

    var offlineEnabled by mutableStateOf(false)
    var offlinePrompt by mutableStateOf("")
    var offlineStyle by mutableStateOf("")
    var offlineWords by mutableStateOf("300")

    var summaryEnabled by mutableStateOf(false)
    var summaryAuto by mutableStateOf(true)
    var summaryCount by mutableStateOf("20")
    var summaryPrompt by mutableStateOf(DEFAULT_SUMMARY_PROMPT)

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
                    offlineEnabled = c.offlineEnabled
                    offlinePrompt = c.offlinePrompt
                    offlineStyle = c.offlineStyle
                    offlineWords = c.offlineWordCount.toString()
                    summaryEnabled = c.summaryEnabled
                    summaryAuto = c.summaryAuto
                    summaryCount = c.summaryCount.toString()
                    summaryPrompt = c.summaryPrompt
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
                linkedWorldBookIds = linkedIds.joinToString(","),
                offlineEnabled = offlineEnabled,
                offlinePrompt = offlinePrompt.trim(),
                offlineStyle = offlineStyle.trim(),
                offlineWordCount = offlineWords.trim().toIntOrNull()?.coerceIn(50, 5000) ?: 300,
                summaryEnabled = summaryEnabled,
                summaryAuto = summaryAuto,
                summaryCount = summaryCount.trim().toIntOrNull()?.coerceIn(1, 500) ?: 20,
                summaryPrompt = summaryPrompt.trim().ifBlank { DEFAULT_SUMMARY_PROMPT }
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
