package com.rumeth.todolistnew.ui.search

import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.addTextChangedListener
import androidx.recyclerview.widget.LinearLayoutManager
import com.rumeth.todolistnew.databinding.ActivitySearchBinding
import com.rumeth.todolistnew.ui.ViewModelFactory
import com.rumeth.todolistnew.ui.items.ItemsActivity
import com.rumeth.todolistnew.ui.lists.ListsActivity
import com.rumeth.todolistnew.ui.search.adapter.SearchResultsAdapter
import com.rumeth.todolistnew.utils.Constants
import com.rumeth.todolistnew.utils.showToast

/**
 * SearchActivity - Comprehensive search functionality for the Todo List app
 *
 * Features implemented:
 * - Search across all lists and items
 * - Filter by lists only or items only
 * - Real-time search as user types
 * - Search results with proper navigation
 * - Empty states and loading indicators
 * - Search history management
 *
 * This activity demonstrates:
 * - MVVM architecture with SearchViewModel
 * - RecyclerView with different view types
 * - Real-time text search with debouncing
 * - Navigation to different screens based on result type
 *
 * Developed by Rumeth Nadawa (rumethnadawa) on 2025-06-22 13:12:43
 */
class SearchActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySearchBinding
    private val viewModel: SearchViewModel by viewModels {
        ViewModelFactory(application)
    }
    private lateinit var searchResultsAdapter: SearchResultsAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySearchBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        setupSearchInput()
        setupFilters()
        observeViewModel()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Search"
    }

    private fun setupRecyclerView() {
        searchResultsAdapter = SearchResultsAdapter(
            onListClick = { listId, listTitle ->
                // Navigate to ItemsActivity to show list contents
                val intent = Intent(this, ItemsActivity::class.java).apply {
                    putExtra(Constants.EXTRA_LIST_ID, listId)
                    putExtra(Constants.EXTRA_LIST_TITLE, listTitle)
                }
                startActivity(intent)
            },
            onItemClick = { itemId, listId, listTitle ->
                // Navigate to ItemsActivity and highlight the specific item
                val intent = Intent(this, ItemsActivity::class.java).apply {
                    putExtra(Constants.EXTRA_LIST_ID, listId)
                    putExtra(Constants.EXTRA_LIST_TITLE, listTitle)
                    putExtra(Constants.EXTRA_ITEM_ID, itemId)
                }
                startActivity(intent)
            }
        )

        binding.rvSearchResults.apply {
            adapter = searchResultsAdapter
            layoutManager = LinearLayoutManager(this@SearchActivity)
        }
    }

    private fun setupSearchInput() {
        binding.etSearch.addTextChangedListener { text ->
            val query = text.toString()
            performSearch(query)
        }

        binding.tilSearch.setEndIconOnClickListener {
            val query = binding.etSearch.text.toString()
            if (query.isNotEmpty()) {
                performSearch(query)
            }
        }

        // Focus on search input when activity starts
        binding.etSearch.requestFocus()
    }

    private fun setupFilters() {
        binding.chipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val query = binding.etSearch.text.toString()
            if (query.isNotEmpty()) {
                when (checkedIds.firstOrNull()) {
                    binding.chipAll.id -> viewModel.performSearch(query)
                    binding.chipLists.id -> viewModel.searchLists(query)
                    binding.chipItems.id -> viewModel.searchItems(query)
                }
            }
        }
    }

    private fun observeViewModel() {
        // Observe search results
        viewModel.searchResults.observe(this) { results ->
            updateSearchResults(results)
        }

        // Observe loading state
        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        }

        // Observe error messages
        viewModel.errorMessage.observe(this) { message ->
            message?.let {
                showToast(it)
                viewModel.clearErrorMessage()
            }
        }

        // Observe search query
        viewModel.searchQuery.observe(this) { query ->
            updateResultsCount(query)
        }
    }

    private fun performSearch(query: String) {
        if (query.trim().isEmpty()) {
            showEmptyState()
            return
        }

        when (binding.chipGroup.checkedChipId) {
            binding.chipAll.id -> viewModel.performSearch(query)
            binding.chipLists.id -> viewModel.searchLists(query)
            binding.chipItems.id -> viewModel.searchItems(query)
            else -> viewModel.performSearch(query)
        }
    }

    private fun updateSearchResults(results: SearchViewModel.SearchResults) {
        if (results.totalResults == 0) {
            showNoResultsState()
        } else {
            showResultsState()
            val unifiedResults = viewModel.getUnifiedSearchResults()
            searchResultsAdapter.submitList(unifiedResults)

            // Update results count
            binding.tvResultsCount.text = "${results.totalResults} result${if (results.totalResults == 1) "" else "s"} found"
        }
    }

    private fun updateResultsCount(query: String) {
        val currentResults = viewModel.searchResults.value
        if (currentResults != null && query.isNotEmpty()) {
            binding.tvResultsCount.visibility = View.VISIBLE
        } else {
            binding.tvResultsCount.visibility = View.GONE
        }
    }

    private fun showEmptyState() {
        binding.rvSearchResults.visibility = View.GONE
        binding.llNoResults.visibility = View.GONE
        binding.llEmptyState.visibility = View.VISIBLE
        binding.tvResultsCount.visibility = View.GONE
    }

    private fun showNoResultsState() {
        binding.rvSearchResults.visibility = View.GONE
        binding.llEmptyState.visibility = View.GONE
        binding.llNoResults.visibility = View.VISIBLE
        binding.tvResultsCount.visibility = View.GONE

        val query = binding.etSearch.text.toString()
        binding.tvNoResultsQuery.text = "No results found for '$query'"
    }

    private fun showResultsState() {
        binding.llEmptyState.visibility = View.GONE
        binding.llNoResults.visibility = View.GONE
        binding.rvSearchResults.visibility = View.VISIBLE
        binding.tvResultsCount.visibility = View.VISIBLE
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                finish()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
}