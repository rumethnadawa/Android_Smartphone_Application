package com.rumeth.todolistnew.data.firebase.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

/**
 * Firebase data model for TodoList
 * This represents the structure of data stored in Firestore
 *
 * Developed by Rumeth Nadawa (rumethnadawa)
 * Current timestamp: 2025-06-22 16:29:15 UTC
 */
data class FirebaseTodoList(
    @DocumentId
    val id: String = "",
    val localId: Long = 0L,
    val title: String = "",
    val userId: String = "",
    @ServerTimestamp
    val createdAt: Date? = null,
    @ServerTimestamp
    val updatedAt: Date? = null,
    val isDeleted: Boolean = false,
    val listId: String = "" // Add this field for restore operations
) {
    constructor() : this("", 0L, "", "", null, null, false, "")
}