package com.rumeth.todolistnew.data.firebase.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.rumeth.todolistnew.data.database.entities.TodoItem
import com.rumeth.todolistnew.data.database.entities.TodoList
import com.rumeth.todolistnew.data.firebase.auth.FirebaseAuthManager
import com.rumeth.todolistnew.data.firebase.model.FirebaseTodoItem
import com.rumeth.todolistnew.data.firebase.model.FirebaseTodoList
import com.rumeth.todolistnew.utils.Constants
import kotlinx.coroutines.tasks.await

/**
 * Firebase Repository for cloud backup and restore operations
 * Handles all Firestore database operations for todo lists and items
 *
 * Features:
 * - Backup local data to Firestore
 * - Restore data from Firestore
 * - Real-time sync capabilities
 * - User-specific data isolation
 * - Conflict resolution
 *
 * Developed by Rumeth Nadawa (rumethnadawa)
 * Current timestamp: 2025-06-22 16:29:15 UTC
 */
class FirebaseRepository(
    private val authManager: FirebaseAuthManager
) {

    private val firestore = FirebaseFirestore.getInstance()
    private val listsCollection = firestore.collection(Constants.FIREBASE_COLLECTION_LISTS)
    private val itemsCollection = firestore.collection(Constants.FIREBASE_COLLECTION_ITEMS)

    /**
     * Check if user is authenticated
     */
    fun isUserAuthenticated(): Boolean {
        return authManager.isUserSignedIn()
    }

    /**
     * Sign in anonymously
     */
    suspend fun signInAnonymously(): Result<com.google.firebase.auth.FirebaseUser> {
        return authManager.signInAnonymously()
    }

    /**
     * Backup all lists to Firebase
     */
    suspend fun backupLists(lists: List<TodoList>): Result<Int> {
        return try {
            val userId = authManager.getUserId()
            var successCount = 0

            lists.forEach { todoList ->
                val firebaseList = FirebaseTodoList(
                    localId = todoList.id,
                    title = todoList.title,
                    userId = userId,
                    isDeleted = false,
                    listId = todoList.id.toString() // Use localId as listId for mapping
                )

                listsCollection.add(firebaseList).await()
                successCount++
            }

            Result.success(successCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Backup all items to Firebase
     */
    suspend fun backupItems(items: List<TodoItem>, firebaseListIds: Map<Long, String>): Result<Int> {
        return try {
            val userId = authManager.getUserId()
            var successCount = 0

            items.forEach { todoItem ->
                val firebaseListId = firebaseListIds[todoItem.listId] ?: return@forEach

                val firebaseItem = FirebaseTodoItem(
                    localId = todoItem.id,
                    listId = firebaseListId,
                    localListId = todoItem.listId,
                    description = todoItem.description,
                    position = todoItem.position,
                    isCompleted = todoItem.isCompleted,
                    userId = userId,
                    isDeleted = false
                )

                itemsCollection.add(firebaseItem).await()
                successCount++
            }

            Result.success(successCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Restore lists from Firebase
     */
    suspend fun restoreLists(): Result<List<FirebaseTodoList>> {
        return try {
            val userId = authManager.getUserId()

            val snapshot = listsCollection
                .whereEqualTo("userId", userId)
                .whereEqualTo("isDeleted", false)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .get()
                .await()

            val lists = snapshot.toObjects(FirebaseTodoList::class.java)
            Result.success(lists)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Restore items from Firebase
     */
    suspend fun restoreItems(): Result<List<FirebaseTodoItem>> {
        return try {
            val userId = authManager.getUserId()

            val snapshot = itemsCollection
                .whereEqualTo("userId", userId)
                .whereEqualTo("isDeleted", false)
                .orderBy("position", Query.Direction.ASCENDING)
                .get()
                .await()

            val items = snapshot.toObjects(FirebaseTodoItem::class.java)
            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Check if user has backup data
     */
    suspend fun hasBackupData(): Result<Boolean> {
        return try {
            val userId = authManager.getUserId()

            val snapshot = listsCollection
                .whereEqualTo("userId", userId)
                .whereEqualTo("isDeleted", false)
                .limit(1)
                .get()
                .await()

            Result.success(!snapshot.isEmpty)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Clear all user's backup data
     */
    suspend fun clearBackupData(): Result<Boolean> {
        return try {
            val userId = authManager.getUserId()

            // Mark lists as deleted
            val listsSnapshot = listsCollection
                .whereEqualTo("userId", userId)
                .get()
                .await()

            listsSnapshot.documents.forEach { document ->
                document.reference.update("isDeleted", true).await()
            }

            // Mark items as deleted
            val itemsSnapshot = itemsCollection
                .whereEqualTo("userId", userId)
                .get()
                .await()

            itemsSnapshot.documents.forEach { document ->
                document.reference.update("isDeleted", true).await()
            }

            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get backup statistics
     */
    suspend fun getBackupStats(): Result<BackupStats> {
        return try {
            val userId = authManager.getUserId()

            val listsSnapshot = listsCollection
                .whereEqualTo("userId", userId)
                .whereEqualTo("isDeleted", false)
                .get()
                .await()

            val itemsSnapshot = itemsCollection
                .whereEqualTo("userId", userId)
                .whereEqualTo("isDeleted", false)
                .get()
                .await()

            val stats = BackupStats(
                totalLists = listsSnapshot.size(),
                totalItems = itemsSnapshot.size(),
                lastBackup = listsSnapshot.documents.maxOfOrNull {
                    it.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                } ?: 0L
            )

            Result.success(stats)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Data class for backup statistics
     */
    data class BackupStats(
        val totalLists: Int,
        val totalItems: Int,
        val lastBackup: Long
    )

    /**
     * Mark a specific list as deleted in Firebase (soft delete)
     */
    suspend fun clearListData(localListId: Long): Result<Boolean> {
        return try {
            val userId = authManager.getUserId()

            // Find the list by local ID and mark as deleted
            val listsSnapshot = listsCollection
                .whereEqualTo("userId", userId)
                .whereEqualTo("localId", localListId)
                .whereEqualTo("isDeleted", false)
                .get()
                .await()

            listsSnapshot.documents.forEach { document ->
                document.reference.update("isDeleted", true).await()
            }

            // Also mark all items in this list as deleted
            val itemsSnapshot = itemsCollection
                .whereEqualTo("userId", userId)
                .whereEqualTo("localListId", localListId)
                .whereEqualTo("isDeleted", false)
                .get()
                .await()

            itemsSnapshot.documents.forEach { document ->
                document.reference.update("isDeleted", true).await()
            }

            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Mark a specific item as deleted in Firebase (soft delete)
     */
    suspend fun clearItemData(localItemId: Long): Result<Boolean> {
        return try {
            val userId = authManager.getUserId()

            // Find the item by local ID and mark as deleted
            val itemsSnapshot = itemsCollection
                .whereEqualTo("userId", userId)
                .whereEqualTo("localId", localItemId)
                .whereEqualTo("isDeleted", false)
                .get()
                .await()

            itemsSnapshot.documents.forEach { document ->
                document.reference.update("isDeleted", true).await()
            }

            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Update a specific item in Firebase
     */
    suspend fun updateItem(todoItem: TodoItem, firebaseListIds: Map<Long, String>): Result<Boolean> {
        return try {
            val userId = authManager.getUserId()
            val firebaseListId = firebaseListIds[todoItem.listId] ?: return Result.failure(Exception("List not found in Firebase"))

            // Find the existing Firebase document for this item
            val existingItemQuery = itemsCollection
                .whereEqualTo("userId", userId)
                .whereEqualTo("localId", todoItem.id)
                .whereEqualTo("isDeleted", false)
                .get()
                .await()

            if (existingItemQuery.documents.isNotEmpty()) {
                // Update existing document
                val documentId = existingItemQuery.documents.first().id
                val updatedData = mapOf(
                    "description" to todoItem.description,
                    "position" to todoItem.position,
                    "isCompleted" to todoItem.isCompleted,
                    "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                )

                itemsCollection.document(documentId).update(updatedData).await()
                Result.success(true)
            } else {
                // Item doesn't exist in Firebase, create it
                val firebaseItem = FirebaseTodoItem(
                    localId = todoItem.id,
                    listId = firebaseListId,
                    localListId = todoItem.listId,
                    description = todoItem.description,
                    position = todoItem.position,
                    isCompleted = todoItem.isCompleted,
                    userId = userId,
                    isDeleted = false
                )
                itemsCollection.add(firebaseItem).await()
                Result.success(true)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Update a specific list in Firebase
     */
    suspend fun updateList(todoList: TodoList): Result<Boolean> {
        return try {
            val userId = authManager.getUserId()

            // Find the existing Firebase document for this list
            val existingListQuery = listsCollection
                .whereEqualTo("userId", userId)
                .whereEqualTo("localId", todoList.id)
                .whereEqualTo("isDeleted", false)
                .get()
                .await()

            if (existingListQuery.documents.isNotEmpty()) {
                // Update existing document
                val documentId = existingListQuery.documents.first().id
                val updatedData = mapOf(
                    "title" to todoList.title,
                    "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                )

                listsCollection.document(documentId).update(updatedData).await()
                Result.success(true)
            } else {
                // List doesn't exist in Firebase, create it
                val firebaseList = FirebaseTodoList(
                    localId = todoList.id,
                    title = todoList.title,
                    userId = userId,
                    isDeleted = false
                )
                listsCollection.add(firebaseList).await()
                Result.success(true)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}