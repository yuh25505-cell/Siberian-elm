package com.baiyu.phone.ui.call

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CallRecordEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CallRecordsViewModel(private val app: BaiyuApp) : ViewModel() {
    private val dao = app.db.callRecordDao()

    val records = dao.all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun record(id: String) = records.map { list -> list.firstOrNull { it.id == id } }

    fun rename(r: CallRecordEntity, name: String) {
        viewModelScope.launch { dao.rename(r.id, name.trim()) }
    }

    fun delete(id: String) {
        viewModelScope.launch { dao.delete(id) }
    }
}
