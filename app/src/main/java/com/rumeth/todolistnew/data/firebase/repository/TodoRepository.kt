package com.rumeth.todolistnew.data.repository

import androidx.lifecycle.LiveData
import com.rumeth.todolistnew.data.database.dao.TodoItemDao
import com.rumeth.todolistnew.data.database.dao.TodoListDao
import com.rumeth.todolistnew.data.database.entities.TodoItem
import com.rumeth.todolistnew.data.database.entities.TodoList
import com.rumeth.todolistnew.data.firebase.repository.FirebaseRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Repository class that provides a clean API for data access
 * Acts as a single source of truth for the app's data
 * Now includes automatic Firebase synchronization for all operations
 *
 * Developed by Rumeth Nadawa (rumethnadawa)
 * Current timestamp: 2025-06-22 16:29:15 UTC
 */
class TodoRepository(
    private val todoListDao: TodoListDao,
    private val todoItemDao: TodoItemDao,
    private val firebaseRepository: FirebaseRepository
) {

    // TodoList operations
    fun getAllLists(): LiveData<List<TodoList>> = todoListDao.getAllLists()

    suspend fun getAllListsSync(): List<TodoList> = todoListDao.getAllListsSync()

    suspend fun getListById(id: Long): TodoList? = todoListDao.getListById(id)

    suspend fun insertList(todoList: TodoList): Long {
        val listId = todoListDao.insertList(todoList)

        // Sync to Firebase in background
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Check if user is authenticated
                if (!firebaseRepository.isUserAuthenticated()) {
                    println("TodoRepository: User not authenticated, skipping Firebase backup")
                    return@launch
                }

                val newList = todoList.copy(id = listId)
                val result = firebaseRepository.backupLists(listOf(newList))
                if (result.isFailure) {
                    println("TodoRepository: Failed to backup list: ${result.exceptionOrNull()?.message}")
                } else {
                    println("TodoRepository: Successfully backed up list to Firebase")
                }
            } catch (e: Exception) {
                // Log error but don't fail the local operation
                println("TodoRepository: Error backing up list: ${e.message}")
                e.printStackTrace()
            }
        }

        return listId
    }

    suspend fun updateList(todoList: TodoList) {
        todoListDao.updateList(todoList)

        // Sync to Firebase in background - UPDATE existing document
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (!firebaseRepository.isUserAuthenticated()) {
                    println("TodoRepository: User not authenticated, skipping Firebase update")
                    return@launch
                }

                val result = firebaseRepository.updateList(todoList)
                if (result.isFailure) {
                    println("TodoRepository: Failed to update list in Firebase: ${result.exceptionOrNull()?.message}")
                } else {
                    println("TodoRepository: Successfully updated list in Firebase")
                }
            } catch (e: Exception) {
                println("TodoRepository: Error updating list in Firebase: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    suspend fun deleteList(todoList: TodoList) {
        todoListDao.deleteList(todoList)

        // Also delete all items in this list
        val items = todoItemDao.getItemsByListIdSync(todoList.id)
        items.forEach { item ->
            todoItemDao.deleteItem(item)
        }

        // Sync deletion to Firebase in background
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Mark as deleted in Firebase (soft delete)
                firebaseRepository.clearListData(todoList.id)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun deleteListById(id: Long) {
        val todoList = todoListDao.getListById(id)
        todoList?.let { deleteList(it) }
    }

    suspend fun searchLists(searchQuery: String): List<TodoList> = todoListDao.searchLists(searchQuery)

    suspend fun getListCount(): Int = todoListDao.getListCount()

    // TodoItem operations
    fun getItemsByListId(listId: Long): LiveData<List<TodoItem>> = todoItemDao.getItemsByListId(listId)

    suspend fun getItemsByListIdSync(listId: Long): List<TodoItem> = todoItemDao.getItemsByListIdSync(listId)

    suspend fun getItemById(id: Long): TodoItem? = todoItemDao.getItemById(id)

    suspend fun insertItem(todoItem: TodoItem): Long {
        val itemId = todoItemDao.insertItem(todoItem)

        // Sync to Firebase in background
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (!firebaseRepository.isUserAuthenticated()) {
                    println("TodoRepository: User not authenticated, skipping Firebase backup")
                    return@launch
                }

                val newItem = todoItem.copy(id = itemId)
                // We need the Firebase list ID for the item, so we'll create a mapping
                val listFirebaseIds = createListIdMapping()
                val result = firebaseRepository.backupItems(listOf(newItem), listFirebaseIds)
                if (result.isFailure) {
                    println("TodoRepository: Failed to backup item: ${result.exceptionOrNull()?.message}")
                } else {
                    println("TodoRepository: Successfully backed up item to Firebase")
                }
            } catch (e: Exception) {
                println("TodoRepository: Error backing up item: ${e.message}")
                e.printStackTrace()
            }
        }

        return itemId
    }

    suspend fun updateItem(todoItem: TodoItem) {
        todoItemDao.updateItem(todoItem)

        // Sync to Firebase in background - UPDATE existing document
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (!firebaseRepository.isUserAuthenticated()) {
                    println("TodoRepository: User not authenticated, skipping Firebase update")
                    return@launch
                }

                val listFirebaseIds = createListIdMapping()
                val result = firebaseRepository.updateItem(todoItem, listFirebaseIds)
                if (result.isFailure) {
                    println("TodoRepository: Failed to update item in Firebase: ${result.exceptionOrNull()?.message}")
                } else {
                    println("TodoRepository: Successfully updated item in Firebase")
                }
            } catch (e: Exception) {
                println("TodoRepository: Error updating item in Firebase: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    suspend fun deleteItem(todoItem: TodoItem) {
        todoItemDao.deleteItem(todoItem)

        // Sync deletion to Firebase in background
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Mark as deleted in Firebase (soft delete)
                firebaseRepository.clearItemData(todoItem.id)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun deleteItemById(id: Long) {
        val todoItem = todoItemDao.getItemById(id)
        todoItem?.let { deleteItem(it) }
    }

    suspend fun searchItems(searchQuery: String): List<TodoItem> = todoItemDao.searchItems(searchQuery)

    suspend fun updateItemPosition(itemId: Long, newPosition: Int) {
        todoItemDao.updateItemPosition(itemId, newPosition)

        // Sync position update to Firebase
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val item = todoItemDao.getItemById(itemId)
                item?.let {
                    val listFirebaseIds = createListIdMapping()
                    firebaseRepository.backupItems(listOf(it), listFirebaseIds)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun getMaxPosition(listId: Long): Int? = todoItemDao.getMaxPosition(listId)

    suspend fun getItemCountByListId(listId: Long): Int = todoItemDao.getItemCountByListId(listId)

    suspend fun getCompletedItemCountByListId(listId: Long): Int = todoItemDao.getCompletedItemCountByListId(listId)

    // Firebase sync operations
    suspend fun syncAllDataToFirebase(): Result<String> {
        return try {
            // First ensure user is authenticated
            if (!firebaseRepository.isUserAuthenticated()) {
                return Result.failure(Exception("User not authenticated. Please sign in to backup data."))
            }

            val lists = getAllListsSync()
            val allItems = mutableListOf<TodoItem>()

            // Collect all items from all lists
            lists.forEach { list ->
                allItems.addAll(getItemsByListIdSync(list.id))
            }

            // Backup lists first
            val listsResult = firebaseRepository.backupLists(lists)
            if (listsResult.isFailure) {
                return Result.failure(listsResult.exceptionOrNull() ?: Exception("Failed to backup lists"))
            }

            // Create mapping for items backup
            val listFirebaseIds = createListIdMapping()

            // Backup items
            val itemsResult = firebaseRepository.backupItems(allItems, listFirebaseIds)
            if (itemsResult.isFailure) {
                return Result.failure(itemsResult.exceptionOrNull() ?: Exception("Failed to backup items"))
            }

            val listsCount = listsResult.getOrNull() ?: 0
            val itemsCount = itemsResult.getOrNull() ?: 0

            Result.success("Successfully synced $listsCount lists and $itemsCount items to Firebase")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Check if user has backup data in Firebase
     */
    suspend fun checkBackupStatus(): Result<String> {
        return try {
            if (!firebaseRepository.isUserAuthenticated()) {
                return Result.failure(Exception("User not authenticated"))
            }

            val hasData = firebaseRepository.hasBackupData()
            if (hasData.isFailure) {
                return Result.failure(hasData.exceptionOrNull() ?: Exception("Failed to check backup status"))
            }

            val backupExists = hasData.getOrNull() ?: false
            if (backupExists) {
                // Get backup statistics
                val statsResult = firebaseRepository.getBackupStats()
                if (statsResult.isSuccess) {
                    val stats = statsResult.getOrNull()!!
                    Result.success("Backup found: ${stats.totalLists} lists and ${stats.totalItems} items")
                } else {
                    Result.success("Backup data exists but unable to get statistics")
                }
            } else {
                Result.success("No backup data found in Firebase")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Force authentication and then check backup
     */
    suspend fun authenticateAndCheckBackup(): Result<String> {
        return try {
            // Force authentication through FirebaseRepository
            val authResult = firebaseRepository.signInAnonymously()
            if (authResult.isFailure) {
                return Result.failure(authResult.exceptionOrNull() ?: Exception("Authentication failed"))
            }

            // Now check backup status
            checkBackupStatus()
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreFromFirebase(): Result<String> {
        return try {
            // First ensure user is authenticated
            if (!firebaseRepository.isUserAuthenticated()) {
                return Result.failure(Exception("User not authenticated. Please sign in to restore data."))
            }

            // Restore lists first
            val listsResult = firebaseRepository.restoreLists()
            if (listsResult.isFailure) {
                return Result.failure(listsResult.exceptionOrNull() ?: Exception("Failed to restore lists"))
            }

            // Restore items
            val itemsResult = firebaseRepository.restoreItems()
            if (itemsResult.isFailure) {
                return Result.failure(itemsResult.exceptionOrNull() ?: Exception("Failed to restore items"))
            }

            val firebaseLists = listsResult.getOrNull() ?: emptyList()
            val firebaseItems = itemsResult.getOrNull() ?: emptyList()

            // Create a mapping from Firebase list IDs to local list IDs
            val firebaseToLocalListMapping = mutableMapOf<String, Long>()

            // Convert and save lists to local database
            firebaseLists.forEach { firebaseList ->
                val localList = TodoList(
                    id = 0, // Auto-generate new ID
                    title = firebaseList.title,
                    createdAt = firebaseList.createdAt?.time ?: System.currentTimeMillis(),
                    updatedAt = firebaseList.updatedAt?.time ?: System.currentTimeMillis()
                )
                val newLocalListId = todoListDao.insertList(localList)
                firebaseToLocalListMapping[firebaseList.listId] = newLocalListId
            }

            // Convert and save items to local database
            firebaseItems.forEach { firebaseItem ->
                val localListId = firebaseToLocalListMapping[firebaseItem.listId]
                if (localListId != null) {
                    val localItem = TodoItem(
                        id = 0, // Auto-generate new ID
                        listId = localListId,
                        description = firebaseItem.description,
                        position = firebaseItem.position,
                        isCompleted = firebaseItem.isCompleted,
                        createdAt = firebaseItem.createdAt?.time ?: System.currentTimeMillis()
                    )
                    todoItemDao.insertItem(localItem)
                }
            }

            Result.success("Successfully restored ${firebaseLists.size} lists and ${firebaseItems.size} items from Firebase")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Helper method to create mapping between local list IDs and Firebase IDs
    private suspend fun createListIdMapping(): Map<Long, String> {
        // This is a simplified version - in a real app you'd maintain this mapping
        // For now, we'll use the local ID as a string
        val lists = getAllListsSync()
        return lists.associate { it.id to it.id.toString() }
    }
}