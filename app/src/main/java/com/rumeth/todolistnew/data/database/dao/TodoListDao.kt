package com.rumeth.todolistnew.data.database.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.rumeth.todolistnew.data.database.entities.TodoList

/**
 * Data Access Object for TodoList operations
 * Updated with synchronous methods for Firebase integration
 *
 * Developed by Rumeth Nadawa (rumethnadawa)
 * Current timestamp: 2025-06-22 16:29:15 UTC
 */
@Dao
interface TodoListDao {

    @Query("SELECT * FROM todo_lists ORDER BY createdAt DESC")
    fun getAllLists(): LiveData<List<TodoList>>

    @Query("SELECT * FROM todo_lists ORDER BY createdAt DESC")
    suspend fun getAllListsSync(): List<TodoList>

    @Query("SELECT * FROM todo_lists WHERE id = :id")
    suspend fun getListById(id: Long): TodoList?

    @Insert
    suspend fun insertList(todoList: TodoList): Long

    @Update
    suspend fun updateList(todoList: TodoList)

    @Delete
    suspend fun deleteList(todoList: TodoList)

    @Query("DELETE FROM todo_lists WHERE id = :id")
    suspend fun deleteListById(id: Long)

    @Query("SELECT * FROM todo_lists WHERE title LIKE '%' || :searchQuery || '%'")
    suspend fun searchLists(searchQuery: String): List<TodoList>

    @Query("SELECT COUNT(*) FROM todo_lists")
    suspend fun getListCount(): Int
}