package com.example.trace.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.trace.data.local.AppDatabase
import com.example.trace.data.local.entity.TagEntity
import com.example.trace.data.model.FileModel
import com.example.trace.data.repository.FileRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class FilesViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = FileRepository(application, db.fileDao(), db.tagDao())

    private val searchQuery = MutableStateFlow("")
    private val selectedTagIds = MutableStateFlow<Set<Long>>(emptySet())

    // НОВОЕ: Список всех тегов для фильтров
    private val _allTags = MutableStateFlow<List<TagEntity>>(emptyList())
    val allTags: StateFlow<List<TagEntity>> = _allTags.asStateFlow()

    init {
        viewModelScope.launch {
            _allTags.value = db.tagDao().getAllTags().first()
        }
    }

    val files: StateFlow<List<FileModel>> = combine(searchQuery, selectedTagIds) { query, tags ->
        Pair(query, tags)
    }.flatMapLatest { (query, tags) ->
        val baseFlow = if (query.isEmpty()) {
            repository.getAllFiles()
        } else {
            repository.searchFilesWithTags(query)
        }

        baseFlow.flatMapLatest { files ->
            if (tags.isEmpty()) {
                flowOf(files)
            } else {
                flowOf(files.filter { file ->
                    file.tags.any { tag -> tags.contains(tag.id) }
                })
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
    }

    fun onTagsSelected(tagIds: Set<Long>) {
        selectedTagIds.value = tagIds
    }

    fun resetFilters() {
        searchQuery.value = ""
        selectedTagIds.value = emptySet()
    }

    fun getSelectedTagIds(): Set<Long> = selectedTagIds.value
    fun getSearchQuery(): String = searchQuery.value
}