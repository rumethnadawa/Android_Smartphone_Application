package com.rumeth.todolistnew.ui.items

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.rumeth.todolistnew.data.database.TodoDatabase
import com.rumeth.todolistnew.data.database.entities.TodoItem
import com.rumeth.todolistnew.data.repository.TodoRepository
import com.rumeth.todolistnew.data.firebase.repository.FirebaseRepository
import com.rumeth.todolistnew.data.firebase.auth.FirebaseAuthManager
import kotlinx.coroutines.launch

/**
 * ViewModel for ItemsActivity
 * Manages the UI-related data for the items screen
 *
 * Features:
 * - CRUD operations for TodoItems
 * - Position management for drag & drop
 * - Progress tracking
 * - Real-time updates
 *
 * Architecture: MVVM pattern implementation
 * Developed by Rumeth Nadawa (rumethnadawa) on 2025-06-22
 */
class ItemsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: TodoRepository

    // LiveData for UI state
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _errorMessage = MutableLiveData<String>()
    val errorMessage: LiveData<String> = _errorMessage

    private val _operationResult = MutableLiveData<String>()
    val operationResult: LiveData<String> = _operationResult

    private val _progressData = MutableLiveData<ProgressData>()
    val progressData: LiveData<ProgressData> = _progressData

    // Sorting state
    enum class SortOption {
        NAME_ASC, NAME_DESC, DATE_ASC, DATE_DESC, STATUS
    }

    private val _currentSortOption = MutableLiveData<SortOption>(SortOption.DATE_DESC)
    val currentSortOption: LiveData<SortOption> = _currentSortOption

    private val _sortedItems = MutableLiveData<List<TodoItem>>()
    val sortedItems: LiveData<List<TodoItem>> = _sortedItems

    init {
        val database = TodoDatabase.getDatabase(application)
        val authManager = FirebaseAuthManager(application)
        val firebaseRepository = FirebaseRepository(authManager)
        repository = TodoRepository(database.todoListDao(), database.todoItemDao(), firebaseRepository)
    }

    /**
     * Get items for a specific list
     */
    fun getItemsByListId(listId: Long): LiveData<List<TodoItem>> {
        return repository.getItemsByListId(listId)
    }

    /**
     * Insert a new TodoItem
     */
    fun insertItem(listId: Long, description: String) = viewModelScope.launch {
        try {
            _isLoading.value = true
            if (description.trim().isEmpty()) {
                _errorMessage.value = "Item description cannot be empty"
                return@launch
            }

            // Get the next position
            val maxPosition = repository.getMaxPosition(listId) ?: -1
            val newPosition = maxPosition + 1

            val todoItem = TodoItem(
                listId = listId,
                description = description.trim(),
                position = newPosition
            )

            repository.insertItem(todoItem)
            _operationResult.value = "Item added successfully"
        } catch (e: Exception) {
            _errorMessage.value = "Error adding item: ${e.message}"
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Update an existing TodoItem
     */
    fun updateItem(todoItem: TodoItem, newDescription: String) = viewModelScope.launch {
        try {
            _isLoading.value = true
            if (newDescription.trim().isEmpty()) {
                _errorMessage.value = "Item description cannot be empty"
                return@launch
            }

            val updatedItem = todoItem.copy(description = newDescription.trim())
            repository.updateItem(updatedItem)
            _operationResult.value = "Item updated successfully"
        } catch (e: Exception) {
            _errorMessage.value = "Error updating item: ${e.message}"
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Update item completion status
     */
    fun updateItemCompletion(todoItem: TodoItem, isCompleted: Boolean) = viewModelScope.launch {
        try {
            val updatedItem = todoItem.copy(isCompleted = isCompleted)
            repository.updateItem(updatedItem)
        } catch (e: Exception) {
            _errorMessage.value = "Error updating item: ${e.message}"
        }
    }

    /**
     * Delete a TodoItem
     */
    fun deleteItem(todoItem: TodoItem) = viewModelScope.launch {
        try {
            _isLoading.value = true
            repository.deleteItem(todoItem)
            _operationResult.value = "Item deleted successfully"
        } catch (e: Exception) {
            _errorMessage.value = "Error deleting item: ${e.message}"
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Update item positions after drag & drop
     */
    fun updateItemPositions(items: List<TodoItem>) = viewModelScope.launch {
        try {
            items.forEachIndexed { index, item ->
                val updatedItem = item.copy(position = index)
                repository.updateItem(updatedItem)
            }
        } catch (e: Exception) {
            _errorMessage.value = "Error updating positions: ${e.message}"
        }
    }

    /**
     * Calculate and update progress data
     */
    fun updateProgress(items: List<TodoItem>) {
        val totalItems = items.size
        val completedItems = items.count { it.isCompleted }
        val progress = if (totalItems > 0) {
            (completedItems * 100) / totalItems
        } else {
            0
        }

        _progressData.value = ProgressData(
            totalItems = totalItems,
            completedItems = completedItems,
            progress = progress
        )
    }

    /**
     * Sort items based on the selected option
     */
    fun sortItems(items: List<TodoItem>, sortOption: SortOption) {
        _currentSortOption.value = sortOption

        val sortedList = when (sortOption) {
            SortOption.NAME_ASC -> items.sortedBy { it.description.lowercase() }
            SortOption.NAME_DESC -> items.sortedByDescending { it.description.lowercase() }
            SortOption.DATE_ASC -> items.sortedBy { it.createdAt }
            SortOption.DATE_DESC -> items.sortedByDescending { it.createdAt }
            SortOption.STATUS -> items.sortedBy { it.isCompleted }
        }

        _sortedItems.value = sortedList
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

    /**
     * Data class for progress information
     */
    data class ProgressData(
        val totalItems: Int,
        val completedItems: Int,
        val progress: Int
    )
}