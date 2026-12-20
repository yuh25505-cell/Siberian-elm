package com.baiyu.phone.ui.worldbook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.data.repo.WorldBookRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WorldBookListViewModel(private val repo: WorldBookRepository) : ViewModel() {

    val books = repo.books()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories = repo.categories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun createCategory(name: String) {
        viewModelScope.launch { repo.createCategory(name.trim()) }
    }

    fun renameCategory(id: String, name: String) {
        viewModelScope.launch { repo.renameCategory(id, name.trim()) }
    }

    fun deleteCategory(id: String) {
        viewModelScope.launch { repo.deleteCategory(id) }
    }
}
