package com.baiyu.phone.ui.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.repo.CharacterRepository
import com.baiyu.phone.domain.CardImporter
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CharacterListViewModel(
    private val repo: CharacterRepository,
    private val importer: CardImporter
) : ViewModel() {

    val characters = repo.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 和网页版一样：只填个名字就建好一个角色，其余用默认值，之后在聊天设置里改。 */
    fun createChat(name: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            repo.save(
                CharacterEntity(
                    id = newId(),
                    name = name,
                    aiPersona = "你是谁呀。",
                    myPersona = "我是谁呀。",
                    maxMemory = 10,
                    updatedAt = now,
                    createdAt = now
                )
            )
        }
    }

    fun togglePin(c: CharacterEntity) {
        viewModelScope.launch { repo.setPinned(c.id, !c.isPinned) }
    }

    fun delete(id: String) {
        viewModelScope.launch { repo.delete(id) }
    }

    fun import(uri: Uri, onResult: (String?) -> Unit) {
        viewModelScope.launch { onResult(importer.import(uri)) }
    }
}
