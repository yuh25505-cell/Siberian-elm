package com.baiyu.phone.data.repo

import androidx.room.withTransaction
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.AppDatabase
import com.baiyu.phone.data.entity.WorldBookCategoryEntity
import com.baiyu.phone.data.entity.WorldBookEntity
import kotlinx.coroutines.flow.Flow

/** 世界书和世界书分类的存取。删分类时，里面的书变成“没有分类”，不会被删。 */
class WorldBookRepository(private val db: AppDatabase) {

    private val books get() = db.worldBookDao()
    private val categories get() = db.worldBookCategoryDao()

    fun books(): Flow<List<WorldBookEntity>> = books.all()

    fun categories(): Flow<List<WorldBookCategoryEntity>> = categories.all()

    suspend fun getBook(id: String): WorldBookEntity? = books.get(id)

    suspend fun saveBook(b: WorldBookEntity) = books.save(b)

    suspend fun deleteBook(id: String) = books.delete(id)

    suspend fun createCategory(name: String): String {
        val id = newId()
        categories.save(WorldBookCategoryEntity(id, name, System.currentTimeMillis()))
        return id
    }

    suspend fun renameCategory(id: String, name: String) = categories.rename(id, name)

    suspend fun deleteCategory(id: String) {
        db.withTransaction {
            books.clearCategory(id)
            categories.delete(id)
        }
    }
}
