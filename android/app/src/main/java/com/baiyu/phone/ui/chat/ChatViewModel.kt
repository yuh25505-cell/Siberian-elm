package com.baiyu.phone.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.service.ReplyService
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatViewModel(private val app: BaiyuApp, private val cid: String) : ViewModel() {

    private val repo = app.repository

    val messages = repo.messages(cid).cachedIn(viewModelScope)

    val title = app.characters.observe(cid)
        .map { it?.name.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val busy = repo.isBusy(cid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun apiReady(): Boolean = app.apiSettings.config.value.ready

    fun markRead() {
        viewModelScope.launch { app.characters.markRead(cid) }
    }

    fun send(text: String) {
        viewModelScope.launch {
            repo.addUserMessage(cid, text)
            ReplyService.start(app, cid)
        }
    }

    fun stop() = ReplyService.stop(app, cid)
}
