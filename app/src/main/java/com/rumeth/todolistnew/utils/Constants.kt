package com.rumeth.todolistnew.utils

/**
 * Constants used throughout the application
 * Developed by Rumeth Nadawa (rumethnadawa) on 2025-06-22
 */
object Constants {
    const val EXTRA_LIST_ID = "extra_list_id"
    const val EXTRA_LIST_TITLE = "extra_list_title"
    const val EXTRA_ITEM_ID = "extra_item_id"

    const val FIREBASE_COLLECTION_LISTS = "todo_lists"
    const val FIREBASE_COLLECTION_ITEMS = "todo_items"

    const val BACKUP_SUCCESS = "Backup completed successfully"
    const val BACKUP_FAILED = "Backup failed"
    const val RESTORE_SUCCESS = "Restore completed successfully"
    const val RESTORE_FAILED = "Restore failed"

    const val REQUEST_CODE_ADD_LIST = 1001
    const val REQUEST_CODE_EDIT_LIST = 1002
    const val REQUEST_CODE_ADD_ITEM = 2001
    const val REQUEST_CODE_EDIT_ITEM = 2002
}