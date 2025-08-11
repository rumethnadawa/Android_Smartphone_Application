package com.rumeth.todolistnew.data.database.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/**
 * Entity representing a Todo Item
 * Each item belongs to a specific TodoList
 *
 * Developed by Rumeth Nadawa (rumethnadawa) on 2025-06-22 12:30:35
 */
@Entity(
    tableName = "todo_items",
    foreignKeys = [ForeignKey(
        entity = TodoList::class,
        parentColumns = ["id"],
        childColumns = ["listId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class TodoItem(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val listId: Long,
    val description: String,
    val position: Int,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)