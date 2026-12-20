package com.premiumnotes.app.data.repository

import com.premiumnotes.app.data.dao.CategoryDao
import com.premiumnotes.app.data.entity.CategoryEntity
import com.premiumnotes.app.domain.model.Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CategoryRepository(private val categoryDao: CategoryDao) {

    fun observeAll(): Flow<List<Category>> =
        categoryDao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun create(name: String, colorArgb: Long): Long {
        require(name.isNotBlank()) { "Category name must not be blank" }
        return categoryDao.insert(CategoryEntity(name = name.trim(), colorArgb = colorArgb))
    }

    suspend fun rename(id: Long, name: String, colorArgb: Long) {
        require(name.isNotBlank()) { "Category name must not be blank" }
        categoryDao.update(CategoryEntity(id = id, name = name.trim(), colorArgb = colorArgb))
    }

    suspend fun delete(id: Long) = categoryDao.deleteById(id)

    private fun CategoryEntity.toDomain() = Category(id, name, colorArgb)
}
