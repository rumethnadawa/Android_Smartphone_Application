package com.rumeth.todolistnew.ui.lists

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.rumeth.todolistnew.data.database.TodoDatabase
import com.rumeth.todolistnew.data.database.entities.TodoList
import com.rumeth.todolistnew.data.repository.TodoRepository
import com.rumeth.todolistnew.data.firebase.repository.FirebaseRepository
import com.rumeth.todolistnew.data.firebase.auth.FirebaseAuthManager
import kotlinx.coroutines.launch

/**
 * ViewModel for ListsActivity
 * Manages the UI-related data for the lists screen
 *
 * Architecture: MVVM pattern implementation
 * This ViewModel handles all business logic for list operations
 *
 * Developed by Rumeth Nadawa (rumethnadawa) on 2025-06-22 12:30:35
 */
class ListsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: TodoRepository

    // LiveData for UI state
    val allLists: LiveData<List<TodoList>>
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _errorMessage = MutableLiveData<String>()
    val errorMessage: LiveData<String> = _errorMessage

    private val _operationResult = MutableLiveData<String>()
    val operationResult: LiveData<String> = _operationResult

    // Sorting state
    enum class SortOption {
        NAME_ASC, NAME_DESC, DATE_ASC, DATE_DESC
    }

    private val _currentSortOption = MutableLiveData<SortOption>(SortOption.DATE_DESC)
    val currentSortOption: LiveData<SortOption> = _currentSortOption

    private val _sortedLists = MutableLiveData<List<TodoList>>()
    val sortedLists: LiveData<List<TodoList>> = _sortedLists

    init {
        val database = TodoDatabase.getDatabase(application)
        val authManager = FirebaseAuthManager(application)
        val firebaseRepository = FirebaseRepository(authManager)
        repository = TodoRepository(database.todoListDao(), database.todoItemDao(), firebaseRepository)
        allLists = repository.getAllLists()
    }

    /**
     * Insert a new TodoList
     */
    fun insertList(title: String) = viewModelScope.launch {
        try {
            _isLoading.value = true
            if (title.trim().isEmpty()) {
                _errorMessage.value = "List title cannot be empty"
                return@launch
            }

            val todoList = TodoList(title = title.trim())
            repository.insertList(todoList)
            _operationResult.value = "List created successfully"
        } catch (e: Exception) {
            _errorMessage.value = "Error creating list: ${e.message}"
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Update an existing TodoList
     */
    fun updateList(todoList: TodoList, newTitle: String) = viewModelScope.launch {
        try {
            _isLoading.value = true
            if (newTitle.trim().isEmpty()) {
                _errorMessage.value = "List title cannot be empty"
                return@launch
            }

            val updatedList = todoList.copy(
                title = newTitle.trim(),
                updatedAt = System.currentTimeMillis()
            )
            repository.updateList(updatedList)
            _operationResult.value = "List updated successfully"
        } catch (e: Exception) {
            _errorMessage.value = "Error updating list: ${e.message}"
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Delete a TodoList
     */
    fun deleteList(todoList: TodoList) = viewModelScope.launch {
        try {
            _isLoading.value = true
            repository.deleteList(todoList)
            _operationResult.value = "List deleted successfully"
        } catch (e: Exception) {
            _errorMessage.value = "Error deleting list: ${e.message}"
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Get item count and completed count for a list
     */
    suspend fun getListItemInfo(listId: Long): String {
        return try {
            val totalItems = repository.getItemCountByListId(listId)
            val completedItems = repository.getCompletedItemCountByListId(listId)
            "$totalItems items • $completedItems completed"
        } catch (e: Exception) {
            "Error loading items"
        }
    }

    /**
     * Search lists by title
     */
    fun searchLists(query: String, callback: (List<TodoList>) -> Unit) = viewModelScope.launch {
        try {
            val results = if (query.trim().isEmpty()) {
                emptyList()
            } else {
                repository.searchLists(query.trim())
            }
            callback(results)
        } catch (e: Exception) {
            _errorMessage.value = "Error searching lists: ${e.message}"
            callback(emptyList())
        }
    }

    /**
     * Sort lists based on the selected option
     */
    fun sortLists(sortOption: SortOption) {
        _currentSortOption.value = sortOption
        val currentLists = allLists.value ?: return

        val sortedList = when (sortOption) {
            SortOption.NAME_ASC -> currentLists.sortedBy { it.title.lowercase() }
            SortOption.NAME_DESC -> currentLists.sortedByDescending { it.title.lowercase() }
            SortOption.DATE_ASC -> currentLists.sortedBy { it.createdAt }
            SortOption.DATE_DESC -> currentLists.sortedByDescending { it.createdAt }
        }

        _sortedLists.value = sortedList
    }

    /**
     * Get the current sort option for menu state
     */
    fun getCurrentSortOption(): SortOption {
        return _currentSortOption.value ?: SortOption.DATE_DESC
    }

    /**
     * Clear error message
     */
    fun clearErrorMessage() {
        _errorMessage.value = null
    }

    /**
     * Clear operation result message
     */
    fun clearOperationResult() {
        _operationResult.value = null
    }
}