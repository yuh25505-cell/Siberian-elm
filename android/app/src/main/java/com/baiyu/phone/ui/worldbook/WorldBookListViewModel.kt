package com.baiyu.phone.ui.worldbook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.WorldBookEntity
import com.baiyu.phone.data.repo.WorldBookRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject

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

    fun deleteCategoryWithBooks(id: String) {
        val ids = books.value.filter { it.categoryId == id }.map { it.id }
        viewModelScope.launch {
            ids.forEach { repo.deleteBook(it) }
            repo.deleteCategory(id)
        }
    }

    fun deleteBooks(ids: Set<String>, onDone: () -> Unit) {
        viewModelScope.launch {
            ids.forEach { repo.deleteBook(it) }
            onDone()
        }
    }

    /** 导入酒馆世界书：文件名当分类名，comment 当书名；名字或内容为空的跳过。 */
    fun importBooks(fileName: String, text: String, onDone: (String, String) -> Unit) {
        viewModelScope.launch {
            val entries = runCatching {
                val data = JSONObject(text.removePrefix("\uFEFF"))
                val map = data.optJSONObject("entries")
                if (map != null) {
                    map.keys().asSequence().toList().mapNotNull { k -> map.optJSONObject(k)?.let { k to it } }
                } else {
                    val list = data.getJSONArray("entries")
                    (0 until list.length()).mapNotNull { i -> list.optJSONObject(i)?.let { i.toString() to it } }
                }
            }.getOrNull()
            if (entries == null) {
                onDone("导入失败", "文件格式无效。")
                return@launch
            }
            val found = entries.mapNotNull { (key, o) ->
                val name = o.optString("comment").trim().ifEmpty { "条目 $key" }
                val content = o.optString("content").trim()
                if (content.isEmpty()) null else name to content
            }
            if (found.isEmpty()) {
                onDone("提示", "没有找到任何可导入的有效条目。")
                return@launch
            }
            val category = fileName.replace(Regex("\\.(json|jsonl)$", RegexOption.IGNORE_CASE), "").trim()
                .ifEmpty { "导入的世界书" }
            val categoryId = categories.value.firstOrNull { it.name == category }?.id
                ?: repo.createCategory(category)
            val now = System.currentTimeMillis()
            found.forEachIndexed { i, (name, content) ->
                repo.saveBook(
                    WorldBookEntity(newId(), "", "", "", now + i)
                        .copy(name = name, content = content, categoryId = categoryId)
                )
            }
            onDone("导入成功", "已导入 ${found.size} 个条目到“$category”。")
        }
    }
}
