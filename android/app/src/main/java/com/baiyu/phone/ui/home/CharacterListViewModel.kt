package com.baiyu.phone.ui.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
