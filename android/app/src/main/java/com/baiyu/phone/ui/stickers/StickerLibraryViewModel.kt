package com.baiyu.phone.ui.stickers

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.StickerKind
import com.baiyu.phone.data.repo.BulkResult
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 表情库页面的数据：kind 决定是“我的表情 / AI通用表情 / 角色专属表情”。 */
class StickerLibraryViewModel(app: BaiyuApp, val kind: String, cid: String) : ViewModel() {

    private val repo = app.stickers
    private val owner = if (kind == StickerKind.EXCLUSIVE) cid else ""

    val stickers = when (kind) {
        StickerKind.USER -> repo.user()
        StickerKind.COMMON -> repo.common()
        else -> repo.exclusive(owner)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories = repo.categories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addUris(uris: List<Uri>, categoryId: String, names: List<String>) {
        viewModelScope.launch { repo.addUris(kind, owner, categoryId, uris, names) }
    }

    fun addLines(text: String, categoryId: String, onDone: (BulkResult) -> Unit) {
        viewModelScope.launch { onDone(repo.addFromLines(text, kind, owner, categoryId)) }
    }

    fun rename(id: String, name: String) {
        viewModelScope.launch { repo.rename(id, name) }
    }

    fun move(id: String, categoryId: String) {
        viewModelScope.launch { repo.move(listOf(id), categoryId) }
    }

    fun delete(id: String) {
        viewModelScope.launch { repo.delete(listOf(id)) }
    }

    /** 新建一个分类，把这些表情直接移进去。 */
    fun moveToNew(ids: List<String>, name: String) {
        viewModelScope.launch { repo.move(ids, repo.addCategory(name)) }
    }

    fun addCategory(name: String) {
        viewModelScope.launch { repo.addCategory(name) }
    }

    fun renameCategory(id: String, name: String) {
        viewModelScope.launch { repo.renameCategory(id, name) }
    }

    fun deleteCategoryWithStickers(id: String) {
        viewModelScope.launch { repo.deleteCategoryWithStickers(id) }
    }

    fun deleteCategory(id: String) {
        viewModelScope.launch { repo.deleteCategory(id) }
    }
}
