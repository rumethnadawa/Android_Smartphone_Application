package com.rumeth.todolistnew.utils

import android.content.Context
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.*

/**
 * Extension functions for common operations
 * Developed by Rumeth Nadawa (rumethnadawa) on 2025-06-22
 */

fun Context.showToast(message: String, duration: Int = Toast.LENGTH_SHORT) {
    Toast.makeText(this, message, duration).show()
}

fun Long.toDateString(): String {
    val dateFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
    return dateFormat.format(Date(this))
}

fun String.isValidTitle(): Boolean {
    return this.trim().isNotEmpty() && this.trim().length >= 2
}

fun String.isValidDescription(): Boolean {
    return this.trim().isNotEmpty()
}