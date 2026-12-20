package com.baiyu.phone.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.data.repo.ChatRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ConversationListViewModel(private val repo: ChatRepository) : ViewModel() {

    val conversations = repo.conversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun create(title: String, onCreated: (String) -> Unit) {
        viewModelScope.launch { onCreated(repo.createConversation(title.trim())) }
    }

    fun rename(id: String, title: String) {
        viewModelScope.launch { repo.rename(id, title.trim()) }
    }

    fun delete(id: String) {
        viewModelScope.launch { repo.delete(id) }
    }
}
