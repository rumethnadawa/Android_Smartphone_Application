package com.rumeth.todolistnew.ui.items.adapter

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.rumeth.todolistnew.R
import com.rumeth.todolistnew.data.database.entities.TodoItem
import com.rumeth.todolistnew.databinding.ItemTodoItemBinding
import com.rumeth.todolistnew.utils.toDateString

/**
 * Adapter for displaying TodoItem items in RecyclerView
 * Supports drag & drop reordering and completion tracking
 *
 * Features:
 * - Checkbox for completion status
 * - Drag handle for reordering
 * - Strike-through text for completed items
 * - More options menu
 *
 * This adapter implements drag & drop functionality
 * Code developed by Rumeth Nadawa with assistance from GitHub Copilot
 */
class TodoItemAdapter(
    private val onItemClick: (TodoItem) -> Unit,
    private val onCheckboxClick: (TodoItem, Boolean) -> Unit,
    private val onMoreClick: (TodoItem) -> Unit,
    private val onItemMoved: (Int, Int) -> Unit
) : ListAdapter<TodoItem, TodoItemAdapter.TodoItemViewHolder>(TodoItemDiffCallback()) {

    private var itemTouchHelper: ItemTouchHelper? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TodoItemViewHolder {
        val binding = ItemTodoItemBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return TodoItemViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TodoItemViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    fun setItemTouchHelper(itemTouchHelper: ItemTouchHelper) {
        this.itemTouchHelper = itemTouchHelper
    }

    fun moveItem(fromPosition: Int, toPosition: Int) {
        val currentList = currentList.toMutableList()
        val item = currentList.removeAt(fromPosition)
        currentList.add(toPosition, item)
        submitList(currentList)
    }

    inner class TodoItemViewHolder(
        private val binding: ItemTodoItemBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(todoItem: TodoItem) {
            binding.apply {
                tvItemDescription.text = todoItem.description
                tvCreatedDate.text = "Added: ${todoItem.createdAt.toDateString()}"
                cbCompleted.isChecked = todoItem.isCompleted

                // Update UI based on completion status
                updateCompletionUI(todoItem.isCompleted)

                // Click listeners
                root.setOnClickListener {
                    onItemClick(todoItem)
                }

                cbCompleted.setOnCheckedChangeListener { _, isChecked ->
                    onCheckboxClick(todoItem, isChecked)
                    updateCompletionUI(isChecked)
                }

                ivMore.setOnClickListener {
                    onMoreClick(todoItem)
                }

                // Drag handle
                ivDragHandle.setOnTouchListener { _, _ ->
                    itemTouchHelper?.startDrag(this@TodoItemViewHolder)
                    true
                }
            }
        }

        private fun updateCompletionUI(isCompleted: Boolean) {
            binding.apply {
                if (isCompleted) {
                    // Strike-through text with professional completed styling
                    tvItemDescription.paintFlags = tvItemDescription.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                    tvItemDescription.setTextColor(ContextCompat.getColor(root.context, R.color.completed_text))
                    tvCreatedDate.setTextColor(ContextCompat.getColor(root.context, R.color.text_tertiary))
                    root.setBackgroundColor(ContextCompat.getColor(root.context, R.color.completed_bg))
                    root.alpha = 0.8f
                } else {
                    // Normal text with professional styling
                    tvItemDescription.paintFlags = tvItemDescription.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                    tvItemDescription.setTextColor(ContextCompat.getColor(root.context, R.color.text_primary))
                    tvCreatedDate.setTextColor(ContextCompat.getColor(root.context, R.color.text_secondary))
                    root.setBackgroundColor(ContextCompat.getColor(root.context, R.color.card_background))
                    root.alpha = 1.0f
                }
            }
        }
    }

    class TodoItemDiffCallback : DiffUtil.ItemCallback<TodoItem>() {
        override fun areItemsTheSame(oldItem: TodoItem, newItem: TodoItem): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: TodoItem, newItem: TodoItem): Boolean {
            return oldItem == newItem
        }
    }

    /**
     * ItemTouchHelper callback for drag & drop functionality
     */
    class ItemMoveCallback(
        private val adapter: TodoItemAdapter
    ) : ItemTouchHelper.Callback() {

        override fun getMovementFlags(
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder
        ): Int {
            val dragFlags = ItemTouchHelper.UP or ItemTouchHelper.DOWN
            return makeMovementFlags(dragFlags, 0)
        }

        override fun onMove(
            recyclerView: RecyclerView,
            viewHolder: RecyclerView.ViewHolder,
            target: RecyclerView.ViewHolder
        ): Boolean {
            val fromPosition = viewHolder.adapterPosition
            val toPosition = target.adapterPosition
            adapter.moveItem(fromPosition, toPosition)
            return true
        }

        override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
            // Not implemented - we don't want swipe to delete
        }

        override fun isLongPressDragEnabled(): Boolean {
            return false // We handle drag start manually
        }
    }
}