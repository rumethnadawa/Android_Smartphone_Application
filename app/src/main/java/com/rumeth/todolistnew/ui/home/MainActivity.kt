package com.rumeth.todolistnew.ui.home

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.rumeth.todolistnew.databinding.ActivityMainBinding
import com.rumeth.todolistnew.ui.lists.ListsActivity

/**
 * MainActivity - Home screen of the application
 * Displays welcome message and provides navigation to lists
 *
 * Features implemented:
 * - Welcome message with developer name
 * - Developer information with student ID
 * - Navigation button to lists screen
 *
 * This code was developed by Rumeth Nadawa (rumethnadawa)
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUI()
        setupClickListeners()
    }

    private fun setupUI() {
        // Set up the action bar
        supportActionBar?.title = "Rumeth's Todo List"
    }

    private fun setupClickListeners() {
        binding.btnGoToLists.setOnClickListener {
            // Navigate to Lists Activity
            val intent = Intent(this, ListsActivity::class.java)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        // Add any animations or updates when returning to home screen
    }
}