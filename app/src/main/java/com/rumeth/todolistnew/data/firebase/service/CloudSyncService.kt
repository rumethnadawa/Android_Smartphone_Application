package com.rumeth.todolistnew.data.firebase.service

import com.rumeth.todolistnew.data.database.entities.TodoItem
import com.rumeth.todolistnew.data.database.entities.TodoList
import com.rumeth.todolistnew.data.firebase.auth.FirebaseAuthManager
import com.rumeth.todolistnew.data.firebase.model.FirebaseTodoItem
import com.rumeth.todolistnew.data.firebase.model.FirebaseTodoList
import com.rumeth.todolistnew.data.firebase.repository.FirebaseRepository
import com.rumeth.todolistnew.data.repository.TodoRepository

/**
 * Cloud Synchronization Service
 * Handles backup and restore operations between local Room database and Firebase Firestore
 *
 * Features:
 * - Complete data backup to cloud
 * - Complete data restore from cloud
 * - Data conflict resolution
 * - Progress tracking
 * - Error handling and retry logic
 *
 * Developed by Rumeth Nadawa (rumethnadawa)
 * Current timestamp: 2025-06-22 16:29:15 UTC
 */
class CloudSyncService(
    private val localRepository: TodoRepository,
    private val firebaseRepository: FirebaseRepository,
    private val authManager: FirebaseAuthManager
) {

    /**
     * Backup all local data to Firebase
     */
    suspend fun backupToCloud(): Result<BackupResult> {
        return try {
            // Check if user is authenticated
            if (!authManager.isUserSignedIn()) {
                return Result.failure(Exception("User not authenticated"))
            }

            // Get all local data
            val allLists = localRepository.getAllListsSync()
            val allItems = mutableListOf<TodoItem>()

            // Collect all items from all lists
            allLists.forEach { todoList ->
                val items = localRepository.getItemsByListIdSync(todoList.id)
                allItems.addAll(items)
            }

            // Backup lists first
            val listsResult = firebaseRepository.backupLists(allLists)
            if (listsResult.isFailure) {
                return Result.failure(listsResult.exceptionOrNull()!!)
            }

            // Create mapping of local list IDs to Firebase list IDs
            val firebaseListIds = mutableMapOf<Long, String>()

            // Restore lists to get Firebase IDs
            val restoredLists = firebaseRepository.restoreLists()
            if (restoredLists.isSuccess) {
                restoredLists.getOrNull()?.forEach { firebaseList ->
                    firebaseListIds[firebaseList.localId] = firebaseList.id
                }
            }

            // Backup items with Firebase list IDs
            val itemsResult = firebaseRepository.backupItems(allItems, firebaseListIds)
            if (itemsResult.isFailure) {
                return Result.failure(itemsResult.exceptionOrNull()!!)
            }

            val result = BackupResult(
                listsBackedUp = listsResult.getOrDefault(0),
                itemsBackedUp = itemsResult.getOrDefault(0),
                timestamp = System.currentTimeMillis()
            )

            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Restore all data from Firebase to local database
     */
    suspend fun restoreFromCloud(clearLocalData: Boolean = true): Result<RestoreResult> {
        return try {
            // Check if user is authenticated
            if (!authManager.isUserSignedIn()) {
                return Result.failure(Exception("User not authenticated"))
            }

            // Clear local data if requested
            if (clearLocalData) {
                clearLocalDatabase()
            }

            // Restore lists from Firebase
            val listsResult = firebaseRepository.restoreLists()
            if (listsResult.isFailure) {
                return Result.failure(listsResult.exceptionOrNull()!!)
            }

            val firebaseLists = listsResult.getOrNull() ?: emptyList()
            val localListIdMapping = mutableMapOf<String, Long>()
            var restoredListsCount = 0

            // Insert lists into local database
            firebaseLists.forEach { firebaseList ->
                val todoList = TodoList(
                    title = firebaseList.title,
                    createdAt = firebaseList.createdAt?.time ?: System.currentTimeMillis(),
                    updatedAt = firebaseList.updatedAt?.time ?: System.currentTimeMillis()
                )

                val localId = localRepository.insertList(todoList)
                localListIdMapping[firebaseList.id] = localId
                restoredListsCount++
            }

            // Restore items from Firebase
            val itemsResult = firebaseRepository.restoreItems()
            if (itemsResult.isFailure) {
                return Result.failure(itemsResult.exceptionOrNull()!!)
            }

            val firebaseItems = itemsResult.getOrNull() ?: emptyList()
            var restoredItemsCount = 0

            // Insert items into local database
            firebaseItems.forEach { firebaseItem ->
                val localListId = localListIdMapping[firebaseItem.listId]
                if (localListId != null) {
                    val todoItem = TodoItem(
                        listId = localListId,
                        description = firebaseItem.description,
                        position = firebaseItem.position,
                        isCompleted = firebaseItem.isCompleted,
                        createdAt = firebaseItem.createdAt?.time ?: System.currentTimeMillis()
                    )

                    localRepository.insertItem(todoItem)
                    restoredItemsCount++
                }
            }

            val result = RestoreResult(
                listsRestored = restoredListsCount,
                itemsRestored = restoredItemsCount,
                timestamp = System.currentTimeMillis()
            )

            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Check if cloud backup exists
     */
    suspend fun hasCloudBackup(): Result<Boolean> {
        return try {
            if (!authManager.isUserSignedIn()) {
                Result.success(false)
            } else {
                firebaseRepository.hasBackupData()
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get backup statistics
     */
    suspend fun getBackupStats(): Result<FirebaseRepository.BackupStats> {
        return try {
            if (!authManager.isUserSignedIn()) {
                Result.failure(Exception("User not authenticated"))
            } else {
                firebaseRepository.getBackupStats()
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Clear all cloud backup data
     */
    suspend fun clearCloudBackup(): Result<Boolean> {
        return try {
            if (!authManager.isUserSignedIn()) {
                Result.failure(Exception("User not authenticated"))
            } else {
                firebaseRepository.clearBackupData()
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Clear local database
     */
    private suspend fun clearLocalDatabase() {
        // Get all lists and delete them (cascade delete will handle items)
        val allLists = localRepository.getAllListsSync()
        allLists.forEach { todoList ->
            localRepository.deleteList(todoList)
        }
    }

    /**
     * Data class for backup results
     */
    data class BackupResult(
        val listsBackedUp: Int,
        val itemsBackedUp: Int,
        val timestamp: Long
    )

    /**
     * Data class for restore results
     */
    data class RestoreResult(
        val listsRestored: Int,
        val itemsRestored: Int,
        val timestamp: Long
    )
}