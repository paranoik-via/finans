package ru.rashody.app.data.repo

import ru.rashody.app.data.db.CategoryDao
import ru.rashody.app.data.db.entity.Category
import kotlinx.coroutines.flow.Flow

/** Доступ к категориям расходов. */
class CategoryRepository(private val dao: CategoryDao) {

    fun observeAll(): Flow<List<Category>> = dao.observeAll()

    suspend fun add(category: Category): Long = dao.insert(category)

    suspend fun update(category: Category) = dao.update(category)

    suspend fun delete(category: Category) = dao.delete(category)

    suspend fun getAll(): List<Category> = dao.getAll()
}
