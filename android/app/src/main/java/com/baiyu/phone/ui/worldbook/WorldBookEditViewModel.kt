package com.baiyu.phone.ui.worldbook

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.common.NEW_ID
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.WorldBookEntity
import com.baiyu.phone.data.repo.WorldBookRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WorldBookEditViewModel(private val repo: WorldBookRepository, private val id: String) : ViewModel() {

    val isNew = id == NEW_ID

    var name by mutableStateOf("")
    var content by mutableStateOf("")
    var categoryId by mutableStateOf("")

    var loaded by mutableStateOf(isNew)
        private set

    private var original: WorldBookEntity? = null

    val categories = repo.categories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        if (!isNew) {
            viewModelScope.launch {
                repo.getBook(id)?.let { b ->
                    original = b
                    name = b.name
                    content = b.content
                    categoryId = b.categoryId
                }
                loaded = true
            }
        }
    }

    fun createCategory(title: String) {
        viewModelScope.launch { categoryId = repo.createCategory(title.trim()) }
    }

    fun save(onDone: () -> Unit) {
        if (!loaded) return
        viewModelScope.launch {
            val base = original ?: WorldBookEntity(newId(), "", "", "", System.currentTimeMillis())
            repo.saveBook(
                base.copy(
                    name = name.trim().ifBlank { "未命名" },
                    content = content.trim(),
                    categoryId = categoryId
                )
            )
            onDone()
        }
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            repo.deleteBook(id)
            onDone()
        }
    }
}
