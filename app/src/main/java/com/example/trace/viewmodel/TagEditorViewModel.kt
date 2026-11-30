package com.example.trace.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.trace.data.local.AppDatabase
import com.example.trace.data.local.entity.TagEntity
import com.example.trace.data.model.TagModel
import com.example.trace.data.repository.TagRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TagEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = TagRepository(db.tagDao(), db.tagRelationDao())

    private val _currentTag = MutableStateFlow<TagModel?>(null)
    val currentTag: StateFlow<TagModel?> = _currentTag.asStateFlow()

    private val _parents = MutableStateFlow<List<TagModel>>(emptyList())
    val parents: StateFlow<List<TagModel>> = _parents.asStateFlow()

    private val _children = MutableStateFlow<List<TagModel>>(emptyList())
    val children: StateFlow<List<TagModel>> = _children.asStateFlow()

    private val _allTags = MutableStateFlow<List<TagEntity>>(emptyList())
    val allTags: StateFlow<List<TagEntity>> = _allTags.asStateFlow()

    private val _saveSuccess = MutableSharedFlow<Unit>()
    val saveSuccess: SharedFlow<Unit> = _saveSuccess.asSharedFlow()

    private val _errorEvent = MutableSharedFlow<String>()
    val errorEvent: SharedFlow<String> = _errorEvent.asSharedFlow()

    private val _deleteSuccess = MutableSharedFlow<Unit>()
    val deleteSuccess: SharedFlow<Unit> = _deleteSuccess.asSharedFlow()

    init {
        viewModelScope.launch {
            _allTags.value = db.tagDao().getAllTags().first()
        }
    }

    fun loadTag(tagId: Long) {
        viewModelScope.launch {
            _currentTag.value = repository.getTagById(tagId)
            refreshRelations(tagId)
        }
    }

    private suspend fun refreshRelations(tagId: Long) {
        _parents.value = repository.getParentsOf(tagId)
        _children.value = repository.getChildrenOf(tagId)
    }

    fun saveTagWithRelations(
        tagId: Long?,
        name: String,
        iconUri: String?,
        parentIds: List<Long>,
        childIds: List<Long>
    ) {
        viewModelScope.launch {
            try {
                // 1. Сохраняем/Обновляем сам тег
                val savedId: Long = if (tagId == null) {
                    val result = repository.createTag(name, iconUri)
                    result.getOrNull() ?: throw Exception("Ошибка создания тега")
                } else {
                    repository.updateTag(TagModel(id = tagId, name = name, iconUri = iconUri))
                    tagId
                }

                // 2. Синхронизируем связи
                val currentParentsInDb = repository.getParentsOf(savedId).map { it.id }
                val currentChildrenInDb = repository.getChildrenOf(savedId).map { it.id }

                // Удаляем те, которых нет в новых списках
                currentParentsInDb.forEach { dbParentId ->
                    if (!parentIds.contains(dbParentId)) {
                        repository.removeRelation(dbParentId, savedId)
                    }
                }
                currentChildrenInDb.forEach { dbChildId ->
                    if (!childIds.contains(dbChildId)) {
                        repository.removeRelation(savedId, dbChildId)
                    }
                }

                // Добавляем новых родителей с проверкой на цикл
                parentIds.forEach { parentId ->
                    if (!currentParentsInDb.contains(parentId)) {
                        if (wouldCreateCycle(newParentId = parentId, newChildId = savedId)) {
                            throw Exception("Невозможно добавить связь: это создаст цикл в древе")
                        }
                        val result = repository.addRelation(parentId, savedId)
                        if (result.isFailure) {
                            throw Exception(result.exceptionOrNull()?.message ?: "Ошибка добавления связи")
                        }
                    }
                }

                // Добавляем новых детей с проверкой на цикл
                childIds.forEach { childId ->
                    if (!currentChildrenInDb.contains(childId)) {
                        if (wouldCreateCycle(newParentId = savedId, newChildId = childId)) {
                            throw Exception("Невозможно добавить связь: это создаст цикл в древе")
                        }
                        val result = repository.addRelation(savedId, childId)
                        if (result.isFailure) {
                            throw Exception(result.exceptionOrNull()?.message ?: "Ошибка добавления связи")
                        }
                    }
                }

                _saveSuccess.emit(Unit)
            } catch (e: Exception) {
                _errorEvent.emit(e.message ?: "Неизвестная ошибка")
            }
        }
    }

    // Проверка: создаст ли добавление связи (newParentId -> newChildId) цикл?
    private suspend fun wouldCreateCycle(newParentId: Long, newChildId: Long): Boolean {
        if (newParentId == newChildId) return true
        // Если newParentId уже является потомком newChildId, то добавление связи создаст цикл
        return repository.isDescendant(childId = newParentId, parentId = newChildId)
    }

    fun deleteTag(tagId: Long) {
        viewModelScope.launch {
            val result = repository.deleteTag(tagId)
            result.onSuccess { _deleteSuccess.emit(Unit) }
                .onFailure { _errorEvent.emit(it.message ?: "Ошибка удаления") }
        }
    }

    fun getTagEntityById(id: Long): TagEntity? {
        return _allTags.value.find { it.id == id }
    }
}