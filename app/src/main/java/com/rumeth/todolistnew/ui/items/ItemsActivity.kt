package com.rumeth.todolistnew.ui.items

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.rumeth.todolistnew.R
import com.rumeth.todolistnew.data.database.entities.TodoItem
import com.rumeth.todolistnew.databinding.ActivityItemsBinding
import com.rumeth.todolistnew.ui.ViewModelFactory
import com.rumeth.todolistnew.ui.items.adapter.TodoItemAdapter
import com.rumeth.todolistnew.utils.Constants
import com.rumeth.todolistnew.utils.showToast
import java.util.Collections

/**
 * ItemsActivity - Displays and manages todo items within a specific list
 *
 * Features implemented:
 * - Display all items in a list
 * - Add new items
 * - Edit existing items
 * - Delete items
 * - Mark items as completed/uncompleted
 * - Drag & drop reordering
 * - Progress tracking
 * - Empty state handling
 *
 * This activity demonstrates:
 * - MVVM architecture
 * - RecyclerView with ItemTouchHelper
 * - Real-time progress updates
 * - Material Design components
 *
 * Developed by Rumeth Nadawa (rumethnadawa) on 2025-06-22
 * Some drag & drop code assistance from GitHub Copilot
 */
class ItemsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityItemsBinding
    private val viewModel: ItemsViewModel by viewModels {
        ViewModelFactory(application)
    }
    private lateinit var itemsAdapter: TodoItemAdapter
    private lateinit var itemTouchHelper: ItemTouchHelper

    private var listId: Long = -1
    private var listTitle: String = ""
    private var currentItems: MutableList<TodoItem> = mutableListOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityItemsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        getIntentData()
        setupToolbar()
        setupRecyclerView()
        setupClickListeners()
        observeViewModel()
    }

    private fun getIntentData() {
        listId = intent.getLongExtra(Constants.EXTRA_LIST_ID, -1)
        listTitle = intent.getStringExtra(Constants.EXTRA_LIST_TITLE) ?: "Todo List"

        if (listId == -1L) {
            showToast("Error: Invalid list ID")
            finish()
            return
        }
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = listTitle
    }

    private fun setupRecyclerView() {
        itemsAdapter = TodoItemAdapter(
            onItemClick = { todoItem ->
                // Navigate to item details or edit
                showEditItemDialog(todoItem)
            },
            onCheckboxClick = { todoItem, isChecked ->
                viewModel.updateItemCompletion(todoItem, isChecked)
            },
            onMoreClick = { todoItem ->
                showItemOptionsDialog(todoItem)
            },
            onItemMoved = { fromPosition, toPosition ->
                // Handle drag & drop
                if (fromPosition < toPosition) {
                    for (i in fromPosition until toPosition) {
                        Collections.swap(currentItems, i, i + 1)
                    }
                } else {
                    for (i in fromPosition downTo toPosition + 1) {
                        Collections.swap(currentItems, i, i - 1)
                    }
                }
                itemsAdapter.notifyItemMoved(fromPosition, toPosition)

                // Update positions in database
                viewModel.updateItemPositions(currentItems)
            }
        )

        // Setup ItemTouchHelper for drag & drop
        val callback = TodoItemAdapter.ItemMoveCallback(itemsAdapter)
        itemTouchHelper = ItemTouchHelper(callback)
        itemTouchHelper.attachToRecyclerView(binding.rvItems)
        itemsAdapter.setItemTouchHelper(itemTouchHelper)

        binding.rvItems.apply {
            adapter = itemsAdapter
            layoutManager = LinearLayoutManager(this@ItemsActivity)
        }
    }

    private fun setupClickListeners() {
        binding.fabAddItem.setOnClickListener {
            showAddItemDialog()
        }
    }

    private fun observeViewModel() {
        // Observe items for this list
        viewModel.getItemsByListId(listId).observe(this) { items ->
            currentItems.clear()
            currentItems.addAll(items)
            // Apply current sort when data changes
            viewModel.sortItems(items, viewModel.getCurrentSortOption())
            viewModel.updateProgress(items)
        }

        // Observe sorted items
        viewModel.sortedItems.observe(this) { sortedItems ->
            updateUI(sortedItems)
        }

        // Observe progress data
        viewModel.progressData.observe(this) { progressData ->
            updateProgressUI(progressData)
        }

        // Observe loading state
        viewModel.isLoading.observe(this) { isLoading ->
            // Handle loading state if needed
        }

        // Observe error messages
        viewModel.errorMessage.observe(this) { message ->
            message?.let {
                showToast(it)
                viewModel.clearErrorMessage()
            }
        }

        // Observe operation results
        viewModel.operationResult.observe(this) { message ->
            message?.let {
                showToast(it)
                viewModel.clearOperationResult()
            }
        }
    }

    private fun updateUI(items: List<TodoItem>) {
        if (items.isEmpty()) {
            binding.rvItems.visibility = View.GONE
            binding.llEmptyState.visibility = View.VISIBLE
            binding.cvProgress.visibility = View.GONE
        } else {
            binding.rvItems.visibility = View.VISIBLE
            binding.llEmptyState.visibility = View.GONE
            binding.cvProgress.visibility = View.VISIBLE
            // Don't sort by position - preserve the order from sorting or drag-and-drop
            itemsAdapter.submitList(items)
        }
    }

    private fun updateProgressUI(progressData: ItemsViewModel.ProgressData) {
        binding.apply {
            progressBar.progress = progressData.progress
            tvProgressText.text = "${progressData.completedItems}/${progressData.totalItems} completed"
        }
    }

    private fun showAddItemDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_edit_item, null)
        val tilDescription = dialogView.findViewById<TextInputLayout>(R.id.tilItemDescription)
        val etDescription = dialogView.findViewById<TextInputEditText>(R.id.etItemDescription)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Add New Item")
            .setView(dialogView)
            .setPositiveButton("Add") { _, _ ->
                val description = etDescription.text.toString()
                viewModel.insertItem(listId, description)
            }
            .setNegativeButton("Cancel", null)
            .create()

        dialog.show()

        // Focus on input field
        etDescription.requestFocus()
    }

    private fun showEditItemDialog(todoItem: TodoItem) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_edit_item, null)
        val tilDescription = dialogView.findViewById<TextInputLayout>(R.id.tilItemDescription)
        val etDescription = dialogView.findViewById<TextInputEditText>(R.id.etItemDescription)

        etDescription.setText(todoItem.description)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Edit Item")
            .setView(dialogView)
            .setPositiveButton("Save") { _, _ ->
                val newDescription = etDescription.text.toString()
                viewModel.updateItem(todoItem, newDescription)
            }
            .setNegativeButton("Cancel", null)
            .create()

        dialog.show()

        // Focus and select all text
        etDescription.requestFocus()
        etDescription.selectAll()
    }

    private fun showItemOptionsDialog(todoItem: TodoItem) {
        val options = arrayOf("Edit", "Delete", if (todoItem.isCompleted) "Mark Incomplete" else "Mark Complete")

        MaterialAlertDialogBuilder(this)
            .setTitle(todoItem.description)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showEditItemDialog(todoItem)
                    1 -> showDeleteConfirmationDialog(todoItem)
                    2 -> viewModel.updateItemCompletion(todoItem, !todoItem.isCompleted)
                }
            }
            .show()
    }

    private fun showDeleteConfirmationDialog(todoItem: TodoItem) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Delete Item")
            .setMessage("Are you sure you want to delete this item?\n\n\"${todoItem.description}\"")
            .setPositiveButton("Delete") { _, _ ->
                viewModel.deleteItem(todoItem)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_items, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                finish()
                true
            }
            R.id.sort_by_name_asc -> {
                viewModel.sortItems(currentItems, ItemsViewModel.SortOption.NAME_ASC)
                item.isChecked = true
                true
            }
            R.id.sort_by_name_desc -> {
                viewModel.sortItems(currentItems, ItemsViewModel.SortOption.NAME_DESC)
                item.isChecked = true
                true
            }
            R.id.sort_by_date_asc -> {
                viewModel.sortItems(currentItems, ItemsViewModel.SortOption.DATE_ASC)
                item.isChecked = true
                true
            }
            R.id.sort_by_date_desc -> {
                viewModel.sortItems(currentItems, ItemsViewModel.SortOption.DATE_DESC)
                item.isChecked = true
                true
            }
            R.id.sort_by_status -> {
                viewModel.sortItems(currentItems, ItemsViewModel.SortOption.STATUS)
                item.isChecked = true
                true
            }
            R.id.action_clear_completed -> {
                clearCompletedItems()
                true
            }
            R.id.action_mark_all_complete -> {
                markAllItemsComplete()
                true
            }
            R.id.action_mark_all_incomplete -> {
                markAllItemsIncomplete()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onPrepareOptionsMenu(menu: Menu?): Boolean {
        super.onPrepareOptionsMenu(menu)
        // Set the current sort option as checked
        val currentSort = viewModel.getCurrentSortOption()
        menu?.let {
            when (currentSort) {
                ItemsViewModel.SortOption.NAME_ASC -> it.findItem(R.id.sort_by_name_asc)?.isChecked = true
                ItemsViewModel.SortOption.NAME_DESC -> it.findItem(R.id.sort_by_name_desc)?.isChecked = true
                ItemsViewModel.SortOption.DATE_ASC -> it.findItem(R.id.sort_by_date_asc)?.isChecked = true
                ItemsViewModel.SortOption.DATE_DESC -> it.findItem(R.id.sort_by_date_desc)?.isChecked = true
                ItemsViewModel.SortOption.STATUS -> it.findItem(R.id.sort_by_status)?.isChecked = true
            }
        }
        return true
    }

    private fun clearCompletedItems() {
        val completedItems = currentItems.filter { it.isCompleted }
        if (completedItems.isEmpty()) {
            showToast("No completed items to clear")
            return
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Clear Completed Items")
            .setMessage("Are you sure you want to delete all ${completedItems.size} completed items?")
            .setPositiveButton("Clear") { _, _ ->
                completedItems.forEach { item ->
                    viewModel.deleteItem(item)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun markAllItemsComplete() {
        val incompleteItems = currentItems.filter { !it.isCompleted }
        incompleteItems.forEach { item ->
            viewModel.updateItemCompletion(item, true)
        }
        if (incompleteItems.isNotEmpty()) {
            showToast("Marked ${incompleteItems.size} items as complete")
        }
    }

    private fun markAllItemsIncomplete() {
        val completedItems = currentItems.filter { it.isCompleted }
        completedItems.forEach { item ->
            viewModel.updateItemCompletion(item, false)
        }
        if (completedItems.isNotEmpty()) {
            showToast("Marked ${completedItems.size} items as incomplete")
        }
    }
}