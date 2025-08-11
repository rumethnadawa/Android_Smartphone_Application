package com.rumeth.todolistnew.ui.lists.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.rumeth.todolistnew.data.database.entities.TodoList
import com.rumeth.todolistnew.databinding.ItemTodoListBinding
import com.rumeth.todolistnew.utils.toDateString

/**
 * Adapter for displaying TodoList items in RecyclerView
 * Uses ListAdapter with DiffUtil for efficient updates
 *
 * This adapter was implemented using Android best practices
 * Developed by Rumeth Nadawa (rumethnadawa) on 2025-06-22 12:30:35
 */
class TodoListAdapter(
    private val onListClick: (TodoList) -> Unit,
    private val onMoreClick: (TodoList) -> Unit,
    private val getItemCount: suspend (Long) -> String
) : ListAdapter<TodoList, TodoListAdapter.TodoListViewHolder>(TodoListDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TodoListViewHolder {
        val binding = ItemTodoListBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return TodoListViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TodoListViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    fun moveItem(fromPosition: Int, toPosition: Int) {
        val currentList = currentList.toMutableList()
        val item = currentList.removeAt(fromPosition)
        currentList.add(toPosition, item)
        submitList(currentList)
    }

    inner class TodoListViewHolder(
        private val binding: ItemTodoListBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(todoList: TodoList) {
            binding.apply {
                tvListTitle.text = todoList.title
                tvCreatedDate.text = "Created: ${todoList.createdAt.toDateString()}"
                tvItemCount.text = "Loading..."

                root.setOnClickListener {
                    onListClick(todoList)
                }

                ivMore.setOnClickListener {
                    onMoreClick(todoList)
                }
            }
        }
    }

    class TodoListDiffCallback : DiffUtil.ItemCallback<TodoList>() {
        override fun areItemsTheSame(oldItem: TodoList, newItem: TodoList): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: TodoList, newItem: TodoList): Boolean {
            return oldItem == newItem
        }
    }
}