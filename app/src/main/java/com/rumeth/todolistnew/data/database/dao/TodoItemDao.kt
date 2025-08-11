package com.rumeth.todolistnew.data.database.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.rumeth.todolistnew.data.database.entities.TodoItem

/**
 * Data Access Object for TodoItem operations
 * Updated with synchronous methods for Firebase integration
 *
 * Developed by Rumeth Nadawa (rumethnadawa)
 * Current timestamp: 2025-06-22 16:29:15 UTC
 */
@Dao
interface TodoItemDao {

    @Query("SELECT * FROM todo_items WHERE listId = :listId ORDER BY position ASC")
    fun getItemsByListId(listId: Long): LiveData<List<TodoItem>>

    @Query("SELECT * FROM todo_items WHERE listId = :listId ORDER BY position ASC")
    suspend fun getItemsByListIdSync(listId: Long): List<TodoItem>

    @Query("SELECT * FROM todo_items WHERE id = :id")
    suspend fun getItemById(id: Long): TodoItem?

    @Insert
    suspend fun insertItem(todoItem: TodoItem): Long

    @Update
    suspend fun updateItem(todoItem: TodoItem)

    @Delete
    suspend fun deleteItem(todoItem: TodoItem)

    @Query("DELETE FROM todo_items WHERE id = :id")
    suspend fun deleteItemById(id: Long)

    @Query("SELECT * FROM todo_items WHERE description LIKE '%' || :searchQuery || '%'")
    suspend fun searchItems(searchQuery: String): List<TodoItem>

    @Query("UPDATE todo_items SET position = :newPosition WHERE id = :itemId")
    suspend fun updateItemPosition(itemId: Long, newPosition: Int)

    @Query("SELECT MAX(position) FROM todo_items WHERE listId = :listId")
    suspend fun getMaxPosition(listId: Long): Int?

    @Query("SELECT COUNT(*) FROM todo_items WHERE listId = :listId")
    suspend fun getItemCountByListId(listId: Long): Int

    @Query("SELECT COUNT(*) FROM todo_items WHERE listId = :listId AND isCompleted = 1")
    suspend fun getCompletedItemCountByListId(listId: Long): Int
}