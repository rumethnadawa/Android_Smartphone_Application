package com.rumeth.todolistnew.ui

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.rumeth.todolistnew.ui.items.ItemsViewModel
import com.rumeth.todolistnew.ui.lists.ListsViewModel
import com.rumeth.todolistnew.ui.search.SearchViewModel
import com.rumeth.todolistnew.ui.sync.CloudSyncViewModel

/**
 * ViewModelFactory to create ViewModels with Application parameter
 * Updated to include CloudSyncViewModel for Firebase integration
 *
 * Developed by Rumeth Nadawa (rumethnadawa)
 * Current timestamp: 2025-06-22 17:07:28 UTC
 */
class ViewModelFactory(private val application: Application) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(ListsViewModel::class.java) -> {
                ListsViewModel(application) as T
            }
            modelClass.isAssignableFrom(ItemsViewModel::class.java) -> {
                ItemsViewModel(application) as T
            }
            modelClass.isAssignableFrom(SearchViewModel::class.java) -> {
                SearchViewModel(application) as T
            }
            modelClass.isAssignableFrom(CloudSyncViewModel::class.java) -> {
                CloudSyncViewModel(application) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}