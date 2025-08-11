package com.rumeth.todolistnew.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.rumeth.todolistnew.data.database.dao.TodoItemDao
import com.rumeth.todolistnew.data.database.dao.TodoListDao
import com.rumeth.todolistnew.data.database.entities.TodoItem
import com.rumeth.todolistnew.data.database.entities.TodoList

/**
 * Room database for the Todo List application
 * Contains todo_lists and todo_items tables
 *
 * Developed by Rumeth Nadawa (rumethnadawa) on 2025-06-22 12:30:35
 */
@Database(
    entities = [TodoList::class, TodoItem::class],
    version = 1,
    exportSchema = false
)
abstract class TodoDatabase : RoomDatabase() {

    abstract fun todoListDao(): TodoListDao
    abstract fun todoItemDao(): TodoItemDao

    companion object {
        @Volatile
        private var INSTANCE: TodoDatabase? = null

        fun getDatabase(context: Context): TodoDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    TodoDatabase::class.java,
                    "todo_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}