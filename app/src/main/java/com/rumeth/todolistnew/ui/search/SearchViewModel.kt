package com.rumeth.todolistnew.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.rumeth.todolistnew.data.database.TodoDatabase
import com.rumeth.todolistnew.data.database.entities.TodoItem
import com.rumeth.todolistnew.data.database.entities.TodoList
import com.rumeth.todolistnew.data.repository.TodoRepository
import com.rumeth.todolistnew.data.firebase.repository.FirebaseRepository
import com.rumeth.todolistnew.data.firebase.auth.FirebaseAuthManager
import kotlinx.coroutines.launch

/**
 * ViewModel for SearchActivity
 * Handles search functionality across all lists and items
 *
 * Features:
 * - Search across all todo lists by title
 * - Search across all todo items by description
 * - Combined search results
 * - Search history management
 * - Real-time search suggestions
 *
 * Architecture: MVVM pattern implementation
 * Developed by Rumeth Nadawa (rumethnadawa) on 2025-06-22 12:45:53
 */
class SearchViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: TodoRepository

    // LiveData for UI state
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _errorMessage = MutableLiveData<String>()
    val errorMessage: LiveData<String> = _errorMessage

    private val _searchResults = MutableLiveData<SearchResults>()
    val searchResults: LiveData<SearchResults> = _searchResults

    private val _searchQuery = MutableLiveData<String>()
    val searchQuery: LiveData<String> = _searchQuery

    private val _searchHistory = MutableLiveData<List<String>>()
    val searchHistory: LiveData<List<String>> = _searchHistory

    // Internal search history storage
    private val searchHistoryList = mutableListOf<String>()

    init {
        val database = TodoDatabase.getDatabase(application)
        val authManager = FirebaseAuthManager(application)
        val firebaseRepository = FirebaseRepository(authManager)
        repository = TodoRepository(database.todoListDao(), database.todoItemDao(), firebaseRepository)

        // Initialize empty search results
        _searchResults.value = SearchResults(
            lists = emptyList(),
            items = emptyList(),
            totalResults = 0
        )

        // Load search history (in a real app, this would be from SharedPreferences)
        loadSearchHistory()
    }

    /**
     * Perform search across all lists and items
     */
    fun performSearch(query: String) = viewModelScope.launch {
        if (query.trim().isEmpty()) {
            clearSearchResults()
            return@launch
        }

        try {
            _isLoading.value = true
            _searchQuery.value = query.trim()

            // Search lists and items simultaneously
            val listsResults = repository.searchLists(query.trim())
            val itemsResults = repository.searchItems(query.trim())

            // Create combined search results
            val searchResults = SearchResults(
                lists = listsResults,
                items = itemsResults,
                totalResults = listsResults.size + itemsResults.size
            )

            _searchResults.value = searchResults

            // Add to search history if not empty and not already present
            addToSearchHistory(query.trim())

        } catch (e: Exception) {
            _errorMessage.value = "Error performing search: ${e.message}"
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Search only in lists
     */
    fun searchLists(query: String) = viewModelScope.launch {
        if (query.trim().isEmpty()) {
            clearSearchResults()
            return@launch
        }

        try {
            _isLoading.value = true
            _searchQuery.value = query.trim()

            val listsResults = repository.searchLists(query.trim())

            val searchResults = SearchResults(
                lists = listsResults,
                items = emptyList(),
                totalResults = listsResults.size
            )

            _searchResults.value = searchResults
            addToSearchHistory(query.trim())

        } catch (e: Exception) {
            _errorMessage.value = "Error searching lists: ${e.message}"
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Search only in items
     */
    fun searchItems(query: String) = viewModelScope.launch {
        if (query.trim().isEmpty()) {
            clearSearchResults()
            return@launch
        }

        try {
            _isLoading.value = true
            _searchQuery.value = query.trim()

            val itemsResults = repository.searchItems(query.trim())

            val searchResults = SearchResults(
                lists = emptyList(),
                items = itemsResults,
                totalResults = itemsResults.size
            )

            _searchResults.value = searchResults
            addToSearchHistory(query.trim())

        } catch (e: Exception) {
            _errorMessage.value = "Error searching items: ${e.message}"
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Get all lists and items for browsing when no search query
     */
    fun getAllData() = viewModelScope.launch {
        try {
            _isLoading.value = true

            // Get all lists (we'll need to convert LiveData to one-time fetch)
            val allLists = repository.getAllLists().value ?: emptyList()

            // For items, we need to get all items across all lists
            // This is a simplified approach - in a real app, you might want pagination
            val allItems = mutableListOf<TodoItem>()
            allLists.forEach { list ->
                val items = repository.getItemsByListId(list.id).value ?: emptyList()
                allItems.addAll(items)
            }

            val searchResults = SearchResults(
                lists = allLists,
                items = allItems,
                totalResults = allLists.size + allItems.size
            )

            _searchResults.value = searchResults

        } catch (e: Exception) {
            _errorMessage.value = "Error loading data: ${e.message}"
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Clear search results
     */
    fun clearSearchResults() {
        _searchResults.value = SearchResults(
            lists = emptyList(),
            items = emptyList(),
            totalResults = 0
        )
        _searchQuery.value = ""
    }

    /**
     * Add query to search history
     */
    private fun addToSearchHistory(query: String) {
        if (query.isNotBlank() && !searchHistoryList.contains(query)) {
            searchHistoryList.add(0, query) // Add to beginning

            // Keep only last 10 searches
            if (searchHistoryList.size > 10) {
                searchHistoryList.removeAt(searchHistoryList.size - 1)
            }

            _searchHistory.value = searchHistoryList.toList()

            // In a real app, save to SharedPreferences here
            saveSearchHistory()
        }
    }

    /**
     * Remove item from search history
     */
    fun removeFromSearchHistory(query: String) {
        searchHistoryList.remove(query)
        _searchHistory.value = searchHistoryList.toList()
        saveSearchHistory()
    }

    /**
     * Clear all search history
     */
    fun clearSearchHistory() {
        searchHistoryList.clear()
        _searchHistory.value = emptyList()
        saveSearchHistory()
    }

    /**
     * Get search suggestions based on partial query
     */
    fun getSearchSuggestions(partialQuery: String): List<String> {
        return if (partialQuery.isBlank()) {
            searchHistoryList.take(5) // Show recent searches
        } else {
            searchHistoryList.filter {
                it.contains(partialQuery, ignoreCase = true)
            }.take(5)
        }
    }

    /**
     * Load search history from storage
     * In a real app, this would load from SharedPreferences
     */
    private fun loadSearchHistory() {
        // TODO: Implement SharedPreferences loading
        // For now, just initialize with empty list
        searchHistoryList.clear()
        _searchHistory.value = emptyList()
    }

    /**
     * Save search history to storage
     * In a real app, this would save to SharedPreferences
     */
    private fun saveSearchHistory() {
        // TODO: Implement SharedPreferences saving
        // For now, just keep in memory
    }

    /**
     * Get list by ID for navigation
     */
    suspend fun getListById(listId: Long): TodoList? {
        return try {
            repository.getListById(listId)
        } catch (e: Exception) {
            _errorMessage.value = "Error getting list: ${e.message}"
            null
        }
    }

    /**
     * Get item by ID for navigation
     */
    suspend fun getItemById(itemId: Long): TodoItem? {
        return try {
            repository.getItemById(itemId)
        } catch (e: Exception) {
            _errorMessage.value = "Error getting item: ${e.message}"
            null
        }
    }

    /**
     * Clear error message
     */
    fun clearErrorMessage() {
        _errorMessage.value = null
    }

    /**
     * Data class for search results
     */
    data class SearchResults(
        val lists: List<TodoList>,
        val items: List<TodoItem>,
        val totalResults: Int
    )

    /**
     * Data class for search result item (for unified display)
     */
    data class SearchResultItem(
        val type: SearchResultType,
        val id: Long,
        val title: String,
        val description: String,
        val listId: Long? = null, // For items, reference to parent list
        val listTitle: String? = null, // For items, parent list title
        val createdAt: Long,
        val isCompleted: Boolean = false // For items only
    )

    /**
     * Enum for search result types
     */
    enum class SearchResultType {
        LIST,
        ITEM
    }

    /**
     * Convert search results to unified list for display
     */
    fun getUnifiedSearchResults(): List<SearchResultItem> {
        val currentResults = _searchResults.value ?: return emptyList()
        val unifiedResults = mutableListOf<SearchResultItem>()

        // Add lists
        currentResults.lists.forEach { list ->
            unifiedResults.add(
                SearchResultItem(
                    type = SearchResultType.LIST,
                    id = list.id,
                    title = list.title,
                    description = "List created on ${list.createdAt}",
                    createdAt = list.createdAt
                )
            )
        }

        // Add items (you'll need to get parent list titles)
        currentResults.items.forEach { item ->
            unifiedResults.add(
                SearchResultItem(
                    type = SearchResultType.ITEM,
                    id = item.id,
                    title = item.description,
                    description = "Item in list", // You can enhance this with list title
                    listId = item.listId,
                    createdAt = item.createdAt,
                    isCompleted = item.isCompleted
                )
            )
        }

        // Sort by relevance or date
        return unifiedResults.sortedByDescending { it.createdAt }
    }
}