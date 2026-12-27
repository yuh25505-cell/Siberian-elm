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
import com.baiyu.phone.data.settings.LookStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class CharacterEditViewModel(private val app: BaiyuApp, private val id: String) : ViewModel() {

    val isNew = id == NEW_ID

    var name by mutableStateOf("")
    var aiPersona by mutableStateOf("")
    var myName by mutableStateOf("")
    var myPersona by mutableStateOf("")
    var maxMemory by mutableStateOf("20")
    var replyMin by mutableStateOf("2")
    var replyMax by mutableStateOf("5")
    var linkedIds by mutableStateOf<Set<String>>(emptySet())
    var avatarPath by mutableStateOf("")
    /** 从人设库套用的“我的头像”，点保存才生效。 */
    var pendingMyAvatar by mutableStateOf("")

    var offlineEnabled by mutableStateOf(false)
    var offlinePrompt by mutableStateOf("")
    var offlineStyle by mutableStateOf("")
    var offlineWords by mutableStateOf("300")

    var summaryEnabled by mutableStateOf(false)
    var summaryAuto by mutableStateOf(true)
    var summaryCount by mutableStateOf("20")
    var summaryPrompt by mutableStateOf(DEFAULT_SUMMARY_PROMPT)

    var visualCall by mutableStateOf(false)
    var charCallImage by mutableStateOf("")
    var userCallImage by mutableStateOf("")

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
                    replyMin = c.replyMin.toString()
                    replyMax = c.replyMax.toString()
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
                    visualCall = c.visualCall
                    charCallImage = c.charCallImage
                    userCallImage = c.userCallImage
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

    /** 头像在别处被换掉时（情侣头像），这页跟着换，免得点保存又盖回旧的。 */
    fun refreshAvatar() {
        viewModelScope.launch {
            val old = original ?: return@launch
            val now = app.characters.get(id)?.avatarPath ?: return@launch
            if (avatarPath == old.avatarPath) avatarPath = now
            original = old.copy(avatarPath = now)
        }
    }

    /** 选通话画面的图：forChar 为真是对方画面，否则是我的画面。换图时把还没保存过的旧图删掉。 */
    fun pickCallImage(forChar: Boolean, uri: Uri) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) { app.avatars.saveFromUri(uri) } ?: return@launch
            if (forChar) {
                if (charCallImage != original?.charCallImage.orEmpty()) app.avatars.delete(charCallImage)
                charCallImage = path
            } else {
                if (userCallImage != original?.userCallImage.orEmpty()) app.avatars.delete(userCallImage)
                userCallImage = path
            }
        }
    }

    /** 没保存就离开时，把这次新选的图删掉。 */
    private fun dropUnsavedImages() {
        if (avatarPath != original?.avatarPath.orEmpty()) app.avatars.delete(avatarPath)
        if (charCallImage != original?.charCallImage.orEmpty()) app.avatars.delete(charCallImage)
        if (userCallImage != original?.userCallImage.orEmpty()) app.avatars.delete(userCallImage)
    }

    fun save(onDone: () -> Unit) {
        if (!loaded) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            // 这页开着的时候角色可能自己换过头像：我没动头像就以数据库里最新的为准
            if (!isNew && avatarPath == original?.avatarPath) {
                app.characters.get(id)?.let { latest ->
                    avatarPath = latest.avatarPath
                    original = original?.copy(avatarPath = latest.avatarPath)
                }
            }
            // 这页没有的内容（总结到哪了等）以数据库里最新的为准，免得刚手动总结完又被盖回旧的
            val latest = if (isNew) null else app.characters.get(id)
            val base = latest ?: original ?: CharacterEntity(id = newId(), name = "", updatedAt = now, createdAt = now)
            val low = replyMin.trim().toIntOrNull()?.coerceIn(1, 50) ?: 1
            val high = replyMax.trim().toIntOrNull()?.coerceIn(1, 50) ?: 5
            val entity = base.copy(
                name = name.trim().ifBlank { "未命名" },
                avatarPath = avatarPath,
                aiPersona = aiPersona.trim(),
                myName = myName.trim(),
                myPersona = myPersona.trim(),
                maxMemory = maxMemory.trim().toIntOrNull()?.coerceIn(1, 500) ?: 20,
                replyMin = minOf(low, high),
                replyMax = maxOf(low, high),
                linkedWorldBookIds = linkedIds.joinToString(","),
                offlineEnabled = offlineEnabled,
                offlinePrompt = offlinePrompt.trim(),
                offlineStyle = offlineStyle.trim(),
                offlineWordCount = offlineWords.trim().toIntOrNull()?.coerceIn(50, 5000) ?: 300,
                summaryEnabled = summaryEnabled,
                summaryAuto = summaryAuto,
                summaryCount = summaryCount.trim().toIntOrNull()?.coerceIn(1, 500) ?: 20,
                summaryPrompt = summaryPrompt.trim().ifBlank { DEFAULT_SUMMARY_PROMPT },
                visualCall = visualCall,
                charCallImage = charCallImage,
                userCallImage = userCallImage
            )
            app.characters.save(entity)
            if (pendingMyAvatar.isNotBlank() && File(pendingMyAvatar).exists()) {
                LookStore.get(app).pick(LookStore.myAvatar(entity.id), pendingMyAvatar)
            }
            val oldAvatar = original?.avatarPath.orEmpty()
            if (oldAvatar.isNotBlank() && oldAvatar != avatarPath) app.avatars.delete(oldAvatar)
            val oldChar = original?.charCallImage.orEmpty()
            if (oldChar.isNotBlank() && oldChar != charCallImage) app.avatars.delete(oldChar)
            val oldUser = original?.userCallImage.orEmpty()
            if (oldUser.isNotBlank() && oldUser != userCallImage) app.avatars.delete(oldUser)
            finished = true
            onDone()
        }
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            dropUnsavedImages()
            finished = true
            app.characters.delete(id)
            onDone()
        }
    }

    override fun onCleared() {
        if (!finished) dropUnsavedImages()
        super.onCleared()
    }
}
