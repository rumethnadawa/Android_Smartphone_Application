package com.rumeth.todolistnew.ui.lists

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.rumeth.todolistnew.R
import com.rumeth.todolistnew.data.database.entities.TodoList
import com.rumeth.todolistnew.databinding.ActivityListsBinding
import com.rumeth.todolistnew.ui.ViewModelFactory
import com.rumeth.todolistnew.ui.items.ItemsActivity
import com.rumeth.todolistnew.ui.lists.adapter.TodoListAdapter
import com.rumeth.todolistnew.ui.search.SearchActivity
import com.rumeth.todolistnew.ui.sync.CloudSyncViewModel
import com.rumeth.todolistnew.utils.Constants
import com.rumeth.todolistnew.utils.showToast
import kotlinx.coroutines.launch

/**
 * ListsActivity - Displays all todo lists with Firebase cloud sync integration
 *
 * Features implemented:
 * - Display all lists in RecyclerView
 * - Add new lists
 * - Edit existing lists
 * - Delete lists
 * - Search functionality
 * - Cloud backup to Firebase
 * - Cloud restore from Firebase
 * - Authentication management
 * - Navigation to items screen
 *
 * This activity follows MVVM architecture pattern with Firebase integration
 * Code developed by Rumeth Nadawa (rumethnadawa) on 2025-06-22 17:07:28 UTC
 */
class ListsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityListsBinding

    // Using ViewModelFactory for proper ViewModel creation
    private val viewModel: ListsViewModel by viewModels {
        ViewModelFactory(application)
    }

    private val cloudSyncViewModel: CloudSyncViewModel by viewModels {
        ViewModelFactory(application)
    }

    private lateinit var listsAdapter: TodoListAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityListsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        setupClickListeners()
        observeViewModel()
        observeCloudSyncViewModel()
        setupSearch()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.my_lists)
    }

    private fun setupRecyclerView() {
        listsAdapter = TodoListAdapter(
            onListClick = { todoList ->
                // Navigate to items screen
                val intent = Intent(this, ItemsActivity::class.java).apply {
                    putExtra(Constants.EXTRA_LIST_ID, todoList.id)
                    putExtra(Constants.EXTRA_LIST_TITLE, todoList.title)
                }
                startActivity(intent)
            },
            onMoreClick = { todoList ->
                showListOptionsDialog(todoList)
            },
            getItemCount = { listId ->
                viewModel.getListItemInfo(listId)
            }
        )

        binding.rvLists.apply {
            adapter = listsAdapter
            layoutManager = LinearLayoutManager(this@ListsActivity)
        }

        // Enable drag-and-drop reordering
        val itemTouchHelperCallback = object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                val fromPosition = viewHolder.bindingAdapterPosition
                val toPosition = target.bindingAdapterPosition
                listsAdapter.moveItem(fromPosition, toPosition)
                // TODO: Persist the new order in your data source here
                return true
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                // No swipe action
            }
        }
        ItemTouchHelper(itemTouchHelperCallback).attachToRecyclerView(binding.rvLists)
    }

    private fun setupClickListeners() {
        binding.fabAddList.setOnClickListener {
            showAddListDialog()
        }

        binding.btnBackup.setOnClickListener {
            showBackupDialog()
        }

        binding.btnRestore.setOnClickListener {
            showRestoreDialog()
        }

        binding.tilSearch.setEndIconOnClickListener {
            val query = binding.etSearch.text.toString()
            if (query.isNotEmpty()) {
                performSearch(query)
            }
        }
    }

    private fun setupSearch() {
        binding.etSearch.addTextChangedListener { text ->
            val query = text.toString()
            if (query.isEmpty()) {
                observeAllLists()
            }
        }
    }

    private fun observeViewModel() {
        observeAllLists()

        viewModel.isLoading.observe(this) { isLoading ->
            // Handle loading state if needed
        }

        viewModel.errorMessage.observe(this) { message ->
            message?.let {
                showToast(it)
                viewModel.clearErrorMessage()
            }
        }

        viewModel.operationResult.observe(this) { message ->
            message?.let {
                showToast(it)
                viewModel.clearOperationResult()
            }
        }
    }

    private fun observeCloudSyncViewModel() {
        // Observe authentication status
        cloudSyncViewModel.authStatus.observe(this) { authStatus ->
            updateAuthUI(authStatus)
        }

        // Observe backup progress
        cloudSyncViewModel.backupProgress.observe(this) { progress ->
            progress?.let { updateBackupProgress(it) }
        }

        // Observe loading state
        cloudSyncViewModel.isLoading.observe(this) { isLoading ->
            binding.progressBarSync.visibility = if (isLoading) View.VISIBLE else View.GONE
            // Keep buttons enabled during loading but show loading state
            if (isLoading) {
                binding.btnBackup.text = "Backing up..."
                binding.btnRestore.text = "Restoring..."
            } else {
                binding.btnBackup.text = "Backup to Cloud"
                binding.btnRestore.text = "Restore from Cloud"
            }
        }

        // Observe error messages
        cloudSyncViewModel.errorMessage.observe(this) { message ->
            message?.let {
                showToast("Error: $it")
                cloudSyncViewModel.clearErrorMessage()
            }
        }

        // Observe operation results
        cloudSyncViewModel.operationResult.observe(this) { message ->
            message?.let {
                showToast(it)
                cloudSyncViewModel.clearOperationResult()
            }
        }
    }

    private fun updateAuthUI(authStatus: CloudSyncViewModel.AuthStatus) {
        // Always show cloud sync as ready and enable buttons
        binding.tvAuthStatus.text = "Cloud sync ready"
        binding.tvAuthStatus.visibility = View.VISIBLE
        binding.btnBackup.isEnabled = true
        binding.btnRestore.isEnabled = true
        binding.btnBackup.text = "Backup to Cloud"
        binding.btnRestore.text = "Restore from Cloud"
    }

    private fun updateBackupProgress(progress: CloudSyncViewModel.BackupProgress) {
        binding.tvSyncProgress.text = progress.step
        binding.tvSyncProgress.visibility = View.VISIBLE

        if (progress.progress >= 100) {
            // Hide progress after a delay
            binding.tvSyncProgress.postDelayed({
                binding.tvSyncProgress.visibility = View.GONE
            }, 2000)
        }
    }

    private fun observeAllLists() {
        // Observe both original lists and sorted lists
        viewModel.allLists.observe(this) { lists ->
            // Apply current sort when data changes
            viewModel.sortLists(viewModel.getCurrentSortOption())
        }

        viewModel.sortedLists.observe(this) { sortedLists ->
            updateUI(sortedLists)

            // Update item counts for each list
            sortedLists.forEach { todoList ->
                lifecycleScope.launch {
                    val itemInfo = viewModel.getListItemInfo(todoList.id)
                    updateListItemCount(todoList.id, itemInfo)
                }
            }
        }
    }

    private fun updateUI(lists: List<TodoList>) {
        if (lists.isEmpty()) {
            binding.rvLists.visibility = View.GONE
            binding.llEmptyState.visibility = View.VISIBLE
        } else {
            binding.rvLists.visibility = View.VISIBLE
            binding.llEmptyState.visibility = View.GONE
            listsAdapter.submitList(lists)
        }
    }

    private fun updateListItemCount(listId: Long, itemInfo: String) {
        val adapter = binding.rvLists.adapter as TodoListAdapter
        val itemCount = adapter.itemCount
        for (i in 0 until itemCount) {
            val viewHolder = binding.rvLists.findViewHolderForAdapterPosition(i)
            if (viewHolder is TodoListAdapter.TodoListViewHolder) {
                val todoList = adapter.currentList[i]
                if (todoList.id == listId) {
                    viewHolder.itemView.findViewById<android.widget.TextView>(R.id.tvItemCount)?.text = itemInfo
                    break
                }
            }
        }
    }

    private fun performSearch(query: String) {
        viewModel.searchLists(query) { results ->
            runOnUiThread {
                updateUI(results)
                if (results.isEmpty()) {
                    showToast("No lists found matching '$query'")
                }
            }
        }
    }

    private fun showBackupDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Cloud Backup")
            .setMessage("This will backup all your lists and items to the cloud. Are you sure you want to continue?")
            .setPositiveButton("Backup") { _, _ ->
                performBackup()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showRestoreDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Cloud Restore")
            .setMessage("This will replace all your current data with data from the cloud. This action cannot be undone. Are you sure?")
            .setPositiveButton("Restore") { _, _ ->
                performRestore()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun performBackup() {
        cloudSyncViewModel.backupToCloud()
    }

    private fun performRestore() {
        cloudSyncViewModel.restoreFromCloud(clearLocalData = true)
    }

    private fun showAddListDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_edit_list, null)
        val etTitle = dialogView.findViewById<TextInputEditText>(R.id.etListTitle)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Add New List")
            .setView(dialogView)
            .setPositiveButton("Add") { _, _ ->
                val title = etTitle.text.toString()
                viewModel.insertList(title)
            }
            .setNegativeButton("Cancel", null)
            .create()

        dialog.show()
    }

    private fun showEditListDialog(todoList: TodoList) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_edit_list, null)
        val etTitle = dialogView.findViewById<TextInputEditText>(R.id.etListTitle)

        etTitle.setText(todoList.title)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Edit List")
            .setView(dialogView)
            .setPositiveButton("Save") { _, _ ->
                val newTitle = etTitle.text.toString()
                viewModel.updateList(todoList, newTitle)
            }
            .setNegativeButton("Cancel", null)
            .create()

        dialog.show()
    }

    private fun showListOptionsDialog(todoList: TodoList) {
        val options = arrayOf("Edit", "Delete")

        MaterialAlertDialogBuilder(this)
            .setTitle(todoList.title)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showEditListDialog(todoList)
                    1 -> showDeleteConfirmationDialog(todoList)
                }
            }
            .show()
    }

    private fun showDeleteConfirmationDialog(todoList: TodoList) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Delete List")
            .setMessage("Are you sure you want to delete '${todoList.title}'? This will also delete all items in this list.")
            .setPositiveButton("Delete") { _, _ ->
                viewModel.deleteList(todoList)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_lists, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                finish()
                true
            }
            R.id.action_search -> {
                startActivity(Intent(this, SearchActivity::class.java))
                true
            }
            R.id.sort_by_name_asc -> {
                viewModel.sortLists(ListsViewModel.SortOption.NAME_ASC)
                item.isChecked = true
                true
            }
            R.id.sort_by_name_desc -> {
                viewModel.sortLists(ListsViewModel.SortOption.NAME_DESC)
                item.isChecked = true
                true
            }
            R.id.sort_by_date_asc -> {
                viewModel.sortLists(ListsViewModel.SortOption.DATE_ASC)
                item.isChecked = true
                true
            }
            R.id.sort_by_date_desc -> {
                viewModel.sortLists(ListsViewModel.SortOption.DATE_DESC)
                item.isChecked = true
                true
            }
            R.id.action_cloud_stats -> {
                cloudSyncViewModel.getBackupStats()
                true
            }
            R.id.action_sign_out -> {
                cloudSyncViewModel.signOut()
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
                ListsViewModel.SortOption.NAME_ASC -> it.findItem(R.id.sort_by_name_asc)?.isChecked = true
                ListsViewModel.SortOption.NAME_DESC -> it.findItem(R.id.sort_by_name_desc)?.isChecked = true
                ListsViewModel.SortOption.DATE_ASC -> it.findItem(R.id.sort_by_date_asc)?.isChecked = true
                ListsViewModel.SortOption.DATE_DESC -> it.findItem(R.id.sort_by_date_desc)?.isChecked = true
            }
        }
        return true
    }
}