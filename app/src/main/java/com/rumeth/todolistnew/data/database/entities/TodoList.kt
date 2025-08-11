package com.rumeth.todolistnew.data.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entity representing a Todo List
 * Each list can contain multiple TodoItems
 *
 * Developed by Rumeth Nadawa (rumethnadawa) on 2025-06-22 12:30:35
 */
@Entity(tableName = "todo_lists")
data class TodoList(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)