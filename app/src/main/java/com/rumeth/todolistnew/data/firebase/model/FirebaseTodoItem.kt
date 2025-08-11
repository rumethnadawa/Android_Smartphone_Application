package com.rumeth.todolistnew.data.firebase.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

/**
 * Firebase data model for TodoItem
 * This represents the structure of data stored in Firestore
 *
 * Developed by Rumeth Nadawa (rumethnadawa)
 * Current timestamp: 2025-06-22 16:29:15 UTC
 */
data class FirebaseTodoItem(
    @DocumentId
    val id: String = "",
    val localId: Long = 0L,
    val listId: String = "", // Firebase list ID, not local ID
    val localListId: Long = 0L, // Local list ID for reference
    val description: String = "",
    val position: Int = 0,
    val isCompleted: Boolean = false,
    val userId: String = "",
    @ServerTimestamp
    val createdAt: Date? = null,
    val isDeleted: Boolean = false
) {
    constructor() : this("", 0L, "", 0L, "", 0, false, "", null, false)
}