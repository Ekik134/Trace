package com.example.trace.data.repository

import com.example.trace.data.local.dao.TagDao
import com.example.trace.data.local.dao.TagRelationDao
import com.example.trace.data.local.dao.TagWithCount
import com.example.trace.data.local.entity.TagEntity
import com.example.trace.data.local.entity.TagRelationEntity
import com.example.trace.data.model.TagModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TagRepository(
    private val tagDao: TagDao,
    private val tagRelationDao: TagRelationDao
) {

    // --- ПОЛУЧЕНИЕ ДАННЫХ ---

    fun getAllTags(): Flow<List<TagModel>> {
        return tagDao.getAllTags().map { entities ->
            entities.map { it.toModel() }
        }
    }

    fun getTagsWithFileCount(): Flow<List<TagModel>> {
        return tagDao.getTagsWithFileCount().map { list ->
            list.map { it.tag.toModel(fileCount = it.fileCount) }
        }
    }

    fun searchTags(query: String): Flow<List<TagModel>> {
        return tagDao.searchTags(query).map { entities ->
            entities.map { it.toModel() }
        }
    }

    suspend fun getTagById(tagId: Long): TagModel? {
        return tagDao.getTagById(tagId)?.toModel()
    }

    fun getAllRelations(): Flow<List<TagRelationEntity>> {
        return tagRelationDao.getAllRelations()
    }

    suspend fun getParentsOf(tagId: Long): List<TagModel> {
        val parentRelations = tagRelationDao.getParentsOf(tagId)
        return parentRelations.mapNotNull { relation ->
            tagDao.getTagById(relation.ancestorId)?.toModel()
        }
    }

    suspend fun getChildrenOf(tagId: Long): List<TagModel> {
        val childRelations = tagRelationDao.getChildrenOf(tagId)
        return childRelations.mapNotNull { relation ->
            tagDao.getTagById(relation.descendantId)?.toModel()
        }
    }

    // --- СОЗДАНИЕ И РЕДАКТИРОВАНИЕ ---

    suspend fun createTag(name: String, iconUri: String? = null): Result<Long> {
        return try {
            val tag = TagEntity(name = name, iconUri = iconUri)
            val id = tagDao.insertTag(tag)
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(Exception("Ошибка при создании тега: ${e.message}"))
        }
    }

    suspend fun updateTag(tag: TagModel): Result<Unit> {
        return try {
            tagDao.updateTag(
                TagEntity(id = tag.id, name = tag.name, iconUri = tag.iconUri)
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception("Ошибка при обновлении тега: ${e.message}"))
        }
    }

    suspend fun deleteTag(tagId: Long): Result<Unit> {
        return try {
            val tag = tagDao.getTagById(tagId)
            if (tag != null) {
                tagRelationDao.clearRelationsForTag(tagId)
                tagDao.deleteTag(tag)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception("Ошибка при удалении тега: ${e.message}"))
        }
    }

    // --- УПРАВЛЕНИЕ СВЯЗЯМИ ---

    suspend fun addRelation(parentId: Long, childId: Long): Result<Unit> {
        if (parentId == childId) {
            return Result.failure(Exception("Тег не может быть родителем самому себе"))
        }

        // Проверка на цикл: является ли parentId потомком childId?
        if (isDescendant(childId = parentId, parentId = childId)) {
            return Result.failure(Exception("Невозможно добавить связь: это создаст цикл в древе"))
        }

        // Проверка на дубликат
        val existingParents = tagRelationDao.getParentsOf(childId)
        if (existingParents.any { it.ancestorId == parentId }) {
            return Result.failure(Exception("Этот тег уже добавлен в связи"))
        }

        return try {
            tagRelationDao.insertRelation(TagRelationEntity(parentId, childId))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception("Ошибка при добавлении связи: ${e.message}"))
        }
    }

    suspend fun removeRelation(parentId: Long, childId: Long): Result<Unit> {
        return try {
            val relation = TagRelationEntity(parentId, childId)
            tagRelationDao.deleteRelation(relation)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception("Ошибка при удалении связи: ${e.message}"))
        }
    }

    // --- ПРОВЕРКА ЦИКЛОВ ---

    suspend fun isDescendant(childId: Long, parentId: Long): Boolean {
        return tagRelationDao.isDescendant(childId, parentId)
    }

    // --- МАППИНГ ---

    private fun TagEntity.toModel(fileCount: Int = 0): TagModel {
        return TagModel(
            id = this.id,
            name = this.name,
            iconUri = this.iconUri,
            fileCount = fileCount
        )
    }
}