package com.rumeth.todolistnew.ui.search.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.rumeth.todolistnew.databinding.ItemSearchResultBinding
import com.rumeth.todolistnew.ui.search.SearchViewModel
import com.rumeth.todolistnew.utils.toDateString

/**
 * Adapter for displaying search results in RecyclerView
 * Handles both list and item search results with unified display
 *
 * Features:
 * - Different view types for lists and items
 * - Click handling for navigation
 * - Proper data binding with search highlighting
 *
 * Developed by Rumeth Nadawa (rumethnadawa) on 2025-06-22 13:12:43
 */
class SearchResultsAdapter(
    private val onListClick: (listId: Long, listTitle: String) -> Unit,
    private val onItemClick: (itemId: Long, listId: Long, listTitle: String) -> Unit
) : ListAdapter<SearchViewModel.SearchResultItem, SearchResultsAdapter.SearchResultViewHolder>(SearchResultDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SearchResultViewHolder {
        val binding = ItemSearchResultBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return SearchResultViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SearchResultViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class SearchResultViewHolder(
        private val binding: ItemSearchResultBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(searchResult: SearchViewModel.SearchResultItem) {
            binding.apply {
                tvTitle.text = searchResult.title
                tvDescription.text = searchResult.description
                tvDate.text = "Created: ${searchResult.createdAt.toDateString()}"

                // Set type indicator
                tvType.text = when (searchResult.type) {
                    SearchViewModel.SearchResultType.LIST -> "LIST"
                    SearchViewModel.SearchResultType.ITEM -> "ITEM"
                }

                // Set click listener based on type
                root.setOnClickListener {
                    when (searchResult.type) {
                        SearchViewModel.SearchResultType.LIST -> {
                            onListClick(searchResult.id, searchResult.title)
                        }
                        SearchViewModel.SearchResultType.ITEM -> {
                            searchResult.listId?.let { listId ->
                                onItemClick(
                                    searchResult.id,
                                    listId,
                                    searchResult.listTitle ?: "Unknown List"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    class SearchResultDiffCallback : DiffUtil.ItemCallback<SearchViewModel.SearchResultItem>() {
        override fun areItemsTheSame(
            oldItem: SearchViewModel.SearchResultItem,
            newItem: SearchViewModel.SearchResultItem
        ): Boolean {
            return oldItem.id == newItem.id && oldItem.type == newItem.type
        }

        override fun areContentsTheSame(
            oldItem: SearchViewModel.SearchResultItem,
            newItem: SearchViewModel.SearchResultItem
        ): Boolean {
            return oldItem == newItem
        }
    }
}