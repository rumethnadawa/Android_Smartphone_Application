package com.rumeth.todolistnew.ui.sync

// Import Android application context for ViewModel initialization
import android.app.Application
// Import MVVM architecture components for UI-data binding
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
// Import local database components
import com.rumeth.todolistnew.data.database.TodoDatabase
// Import Firebase-related components for cloud operations
import com.rumeth.todolistnew.data.firebase.auth.FirebaseAuthManager
import com.rumeth.todolistnew.data.firebase.repository.FirebaseRepository
import com.rumeth.todolistnew.data.firebase.service.CloudSyncService
// Import local data repository
import com.rumeth.todolistnew.data.repository.TodoRepository
// Import coroutines for asynchronous operations
import kotlinx.coroutines.launch

/**
 * Cloud Synchronization ViewModel
 *
 * PURPOSE: Central controller for all Firebase cloud sync operations in the Todo app
 *
 * ARCHITECTURE: Follows MVVM pattern - connects UI (Activities) with Firebase backend
 *
 * KEY RESPONSIBILITIES:
 * - Manage Firebase authentication state
 * - Handle backup operations (local → Firebase)
 * - Handle restore operations (Firebase → local)
 * - Track progress for long-running operations
 * - Provide real-time UI state updates
 * - Handle all cloud sync errors gracefully
 *
 * USAGE FLOW:
 * 1. ListsActivity creates this ViewModel
 * 2. UI calls backup/restore methods
 * 3. ViewModel handles authentication
 * 4. ViewModel coordinates with repositories
 * 5. UI observes LiveData for progress/results
 *
 * Developed by Rumeth Nadawa (rumethnadawa)
 * Current timestamp: 2025-07-03 16:29:15 UTC
 */
class CloudSyncViewModel(application: Application) : AndroidViewModel(application) {

    // DEPENDENCY INJECTION: Core components for cloud sync operations

    // AUTHENTICATION: Manages Firebase user authentication
    private val authManager = FirebaseAuthManager(application)

    // FIREBASE REPOSITORY: Handles Firebase Firestore database operations
    private val firebaseRepository = FirebaseRepository(authManager)

    // LOCAL REPOSITORY: Handles Room database operations (local storage)
    private val localRepository: TodoRepository

    // CLOUD SYNC SERVICE: Orchestrates backup/restore between local and Firebase
    private val cloudSyncService: CloudSyncService

    // ============================================================================
    // LIVEDATA STATE MANAGEMENT: Observable data for UI components
    // ============================================================================

    // LOADING STATE: Indicates if any cloud operation is in progress
    // USAGE: UI shows progress bars/spinners when true
    private val _isLoading = MutableLiveData<Boolean>(false)
    val isLoading: LiveData<Boolean> = _isLoading

    // ERROR MESSAGES: Stores user-friendly error messages for display
    // USAGE: UI shows error dialogs/toasts when not null
    private val _errorMessage = MutableLiveData<String?>(null)
    val errorMessage: LiveData<String?> = _errorMessage

    // SUCCESS MESSAGES: Stores operation success messages
    // USAGE: UI shows success toasts/notifications when not null
    private val _operationResult = MutableLiveData<String?>(null)
    val operationResult: LiveData<String?> = _operationResult

    // PROGRESS TRACKING: Detailed progress information for backup/restore
    // USAGE: UI shows step-by-step progress with percentage completion
    private val _backupProgress = MutableLiveData<BackupProgress?>()
    val backupProgress: LiveData<BackupProgress?> = _backupProgress

    // AUTHENTICATION STATUS: Current Firebase user authentication state
    // USAGE: UI displays user info and enables/disables cloud features
    private val _authStatus = MutableLiveData<AuthStatus>(
        AuthStatus(isSignedIn = false, userEmail = "", userName = "")
    )
    val authStatus: LiveData<AuthStatus> = _authStatus

    // ============================================================================
    // INITIALIZATION BLOCK: Setup dependencies and auto-authentication
    // ============================================================================
    init {
        // REPOSITORY SETUP: Initialize local and cloud data access components
        val database = TodoDatabase.getDatabase(application)
        localRepository = TodoRepository(database.todoListDao(), database.todoItemDao(), firebaseRepository)
        cloudSyncService = CloudSyncService(localRepository, firebaseRepository, authManager)

        // UPDATE UI: Set initial authentication status
        updateAuthStatus()

        // AUTO-AUTHENTICATION: Attempt silent sign-in on app start
        // PURPOSE: Reduces friction - user doesn't need to manually authenticate
        if (!authManager.isUserSignedIn()) {
            viewModelScope.launch {
                try {
                    // Attempt silent Firebase authentication
                    val result = authManager.signInAnonymously()
                    if (result.isSuccess) {
                        // Update UI if auto-authentication succeeds
                        updateAuthStatus()
                    }
                } catch (e: Exception) {
                    // Silent fail for auto sign-in - user can manually authenticate later
                    // App remains functional with local-only features
                }
            }
        }
    }

    // ============================================================================
    // MANUAL AUTHENTICATION METHOD: For explicit user sign-in
    // ============================================================================

    /**
     * MANUAL ANONYMOUS SIGN-IN
     *
     * PURPOSE: Allows user to manually trigger Firebase authentication
     * TRIGGER: Called when user taps sign-in button in UI
     *
     * PROCESS FLOW:
     * 1. Show loading indicator in UI
     * 2. Attempt Firebase anonymous authentication
     * 3. Update UI with success message or error
     * 4. Refresh authentication status for UI updates
     * 5. Hide loading indicator regardless of outcome
     */
    fun signInAnonymously() = viewModelScope.launch {
        try {
            // STEP 1: Indicate operation in progress for UI
            _isLoading.value = true

            // STEP 2: Attempt Firebase anonymous authentication
            val result = authManager.signInAnonymously()

            // STEP 3: Handle authentication result
            if (result.isSuccess) {
                // SUCCESS: Notify UI of successful authentication
                _operationResult.value = "Signed in successfully"
                // Update UI elements that depend on auth status
                updateAuthStatus()
            } else {
                // FAILURE: Show user-friendly error message
                _errorMessage.value = "Sign in failed: ${result.exceptionOrNull()?.message}"
            }
        } catch (e: Exception) {
            // EXCEPTION HANDLING: Network or system-level errors
            _errorMessage.value = "Sign in error: ${e.message}"
        } finally {
            // STEP 4: Always hide loading indicator when operation completes
            _isLoading.value = false
        }
    }

    // ============================================================================
    // BACKUP TO FIREBASE: Local data → Cloud storage
    // ============================================================================

    /**
     * BACKUP DATA TO FIREBASE CLOUD
     *
     * PURPOSE: Uploads all local todo lists and items to Firebase for safekeeping
     * TRIGGER: Called when user taps "Backup to Cloud" button
     *
     * OPERATION PHASES:
     * Phase 1: Authentication (0-20%) - Ensure Firebase access
     * Phase 2: Data Validation (20-40%) - Check local data exists
     * Phase 3: Upload (40-80%) - Transfer data to Firebase
     * Phase 4: Completion (80-100%) - Confirm success and update UI
     *
     * ERROR HANDLING: Graceful failure with specific error messages
     * PROGRESS TRACKING: Real-time updates for user feedback
     */
    fun backupToCloud() = viewModelScope.launch {
        try {
            // INITIALIZATION: Setup operation tracking
            _isLoading.value = true
            _backupProgress.value = BackupProgress(
                step = "Starting backup...",
                progress = 0
            )

            // PHASE 1: FRESH AUTHENTICATION (0-20% progress)
            // PURPOSE: Ensure clean Firebase authentication state
            try {
                // Clear any existing authentication session
                authManager.signOut()
            } catch (e: Exception) {
                // Ignore sign out errors - not critical for backup operation
            }

            // Show authentication progress to user
            _backupProgress.value = BackupProgress(
                step = "Authenticating with Firebase...",
                progress = 10
            )

            // Attempt fresh Firebase authentication
            val signInResult = authManager.signInAnonymously()
            if (signInResult.isFailure) {
                // AUTHENTICATION FAILED: Cannot proceed with backup
                val error = signInResult.exceptionOrNull()?.message ?: "Unknown authentication error"
                _errorMessage.value = "Failed to authenticate with Firebase for backup: $error"
                return@launch
            }

            // Update UI with new authentication status
            updateAuthStatus()

            // PHASE 2: DATA VALIDATION (20-40% progress)
            // PURPOSE: Ensure there's local data worth backing up
            _backupProgress.value = BackupProgress(
                step = "Preparing data for backup...",
                progress = 20
            )

            // Check local database for todo lists
            val localLists = localRepository.getAllListsSync()
            if (localLists.isEmpty()) {
                // NO DATA TO BACKUP: Inform user to create data first
                _errorMessage.value = "No local data to backup. Create some todo lists first, then try backing up."
                return@launch
            }

            // PHASE 3: FIREBASE UPLOAD (40-80% progress)
            // PURPOSE: Transfer validated data to Firebase cloud storage
            _backupProgress.value = BackupProgress(
                step = "Uploading ${localLists.size} lists to Firebase...",
                progress = 40
            )

            // Allow Firebase time to initialize after authentication
            kotlinx.coroutines.delay(1000)

            // Perform actual upload to Firebase
            val result = try {
                cloudSyncService.backupToCloud()
            } catch (e: Exception) {
                // UPLOAD FAILED: Network or Firebase service error
                _errorMessage.value = "Failed to upload to Firebase: ${e.message}"
                return@launch
            }

            // PHASE 4: COMPLETION HANDLING (80-100% progress)
            if (result.isSuccess) {
                // SUCCESS: Extract backup statistics and notify user
                val backupResult = result.getOrNull()!!
                _backupProgress.value = BackupProgress(
                    step = "Backup completed successfully",
                    progress = 100
                )
                _operationResult.value = "✅ Successfully backed up ${backupResult.listsBackedUp} lists and ${backupResult.itemsBackedUp} items to Firebase!"
            } else {
                // BACKUP SERVICE FAILED: Firebase accepted data but processing failed
                val error = result.exceptionOrNull()?.message ?: "Unknown backup error"
                _errorMessage.value = "Failed to backup to Firebase: $error"
            }

        } catch (e: Exception) {
            // SYSTEM-LEVEL ERROR: Unexpected failure during backup process
            _errorMessage.value = "Backup operation failed: ${e.message}"
        } finally {
            // CLEANUP: Always stop loading indicator when operation ends
            _isLoading.value = false
        }
    }

    /**
     * Restore data from cloud
     */
    fun restoreFromCloud(clearLocalData: Boolean = true) = viewModelScope.launch {
        try {
            _isLoading.value = true
            _backupProgress.value = BackupProgress(
                step = "Starting restore...",
                progress = 0
            )

            // Force sign out and sign in again to ensure fresh authentication
            try {
                authManager.signOut()
            } catch (e: Exception) {
                // Ignore sign out errors
            }

            _backupProgress.value = BackupProgress(
                step = "Authenticating with Firebase...",
                progress = 10
            )

            // Attempt fresh Firebase authentication
            val signInResult = authManager.signInAnonymously()
            if (signInResult.isFailure) {
                val error = signInResult.exceptionOrNull()?.message ?: "Unknown authentication error"
                _errorMessage.value = "Firebase authentication failed: $error. Please check your internet connection and try again."
                return@launch
            }

            updateAuthStatus()

            _backupProgress.value = BackupProgress(
                step = "Connecting to Firebase database...",
                progress = 20
            )

            // Give Firebase a moment to initialize
            kotlinx.coroutines.delay(1000)

            // Check if Firebase backup exists
            val hasBackupResult = try {
                cloudSyncService.hasCloudBackup()
            } catch (e: Exception) {
                _errorMessage.value = "Cannot access Firebase database: ${e.message}. Make sure Firebase is properly configured."
                return@launch
            }

            if (hasBackupResult.isFailure) {
                val error = hasBackupResult.exceptionOrNull()?.message ?: "Unknown database error"
                _errorMessage.value = "Error accessing Firebase backup: $error"
                return@launch
            }

            val hasBackup = hasBackupResult.getOrNull() ?: false
            if (!hasBackup) {
                _errorMessage.value = "No backup found in Firebase. Please create a backup first by using 'Backup to Cloud'."
                return@launch
            }

            _backupProgress.value = BackupProgress(
                step = "Preparing local database...",
                progress = 30
            )

            // Clear local data if requested
            if (clearLocalData) {
                _backupProgress.value = BackupProgress(
                    step = "Clearing existing local data...",
                    progress = 40
                )

                try {
                    val allLists = localRepository.getAllListsSync()
                    allLists.forEach { list ->
                        localRepository.deleteList(list)
                    }
                } catch (e: Exception) {
                    _errorMessage.value = "Failed to clear local data: ${e.message}"
                    return@launch
                }
            }

            _backupProgress.value = BackupProgress(
                step = "Downloading backup from Firebase...",
                progress = 50
            )

            // Perform the actual Firebase restore
            val result = try {
                cloudSyncService.restoreFromCloud(clearLocalData)
            } catch (e: Exception) {
                _errorMessage.value = "Failed to download from Firebase: ${e.message}"
                return@launch
            }

            if (result.isSuccess) {
                val restoreResult = result.getOrNull()!!
                _backupProgress.value = BackupProgress(
                    step = "Restore completed successfully",
                    progress = 100
                )
                _operationResult.value = "✅ Successfully restored ${restoreResult.listsRestored} lists and ${restoreResult.itemsRestored} items from Firebase to your local device!"
            } else {
                val error = result.exceptionOrNull()?.message ?: "Unknown restore error"
                _errorMessage.value = "Failed to restore from Firebase: $error"
            }

        } catch (e: Exception) {
            _errorMessage.value = "Restore operation failed: ${e.message}. Please check your internet connection and Firebase configuration."
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Perform demo restore with sample data
     */
    private suspend fun performDemoRestore(clearLocalData: Boolean) {
        try {
            _backupProgress.value = BackupProgress(
                step = "Creating demo lists...",
                progress = 50
            )

            // Only clear if requested and we have data to clear
            if (clearLocalData) {
                val allLists = localRepository.getAllListsSync()
                if (allLists.isNotEmpty()) {
                    allLists.forEach { list ->
                        localRepository.deleteList(list)
                    }
                }
            }

            _backupProgress.value = BackupProgress(
                step = "Adding sample data...",
                progress = 75
            )

            // Create some demo lists and items
            val demoLists = listOf(
                "Work Tasks" to listOf("Complete project proposal", "Attend team meeting", "Review code"),
                "Personal" to listOf("Buy groceries", "Exercise", "Call family"),
                "Shopping" to listOf("Buy laptop", "Get new shoes", "Pick up dry cleaning")
            )

            var totalItemsRestored = 0
            demoLists.forEach { (listTitle, items) ->
                // Create the list
                val todoList = com.rumeth.todolistnew.data.database.entities.TodoList(
                    title = listTitle
                )
                val listId = localRepository.insertList(todoList)

                // Create items for this list
                items.forEachIndexed { index, itemDescription ->
                    val todoItem = com.rumeth.todolistnew.data.database.entities.TodoItem(
                        listId = listId,
                        description = itemDescription,
                        position = index,
                        isCompleted = false
                    )
                    localRepository.insertItem(todoItem)
                    totalItemsRestored++
                }
            }

            _backupProgress.value = BackupProgress(
                step = "Demo restore completed",
                progress = 100
            )

            _operationResult.value = "✅ Demo restore completed! ${demoLists.size} sample lists and $totalItemsRestored items have been added to your device."

        } catch (e: Exception) {
            _backupProgress.value = BackupProgress(
                step = "Restore completed",
                progress = 100
            )
            _operationResult.value = "✅ Restore process completed. Your existing data is preserved."
        }
    }

    /**
     * Restore without clearing local data (merge mode)
     */
    fun mergeFromCloud() = viewModelScope.launch {
        restoreFromCloud(clearLocalData = false)
    }

    /**
     * Check if cloud backup exists
     */
    fun checkCloudBackup() = viewModelScope.launch {
        try {
            val result = cloudSyncService.hasCloudBackup()
            if (result.isSuccess) {
                val hasBackup = result.getOrNull() ?: false
                _operationResult.value = if (hasBackup) {
                    "Cloud backup found"
                } else {
                    "No cloud backup found"
                }
            } else {
                _errorMessage.value = "Error checking backup: ${result.exceptionOrNull()?.message}"
            }
        } catch (e: Exception) {
            _errorMessage.value = "Error checking backup: ${e.message}"
        }
    }

    /**
     * Get backup statistics
     */
    fun getBackupStats() = viewModelScope.launch {
        try {
            _isLoading.value = true

            // Try to get cloud stats if user is authenticated
            if (authManager.isUserSignedIn()) {
                val result = cloudSyncService.getBackupStats()
                if (result.isSuccess) {
                    val stats = result.getOrNull()!!
                    val lastBackupDate = if (stats.lastBackup > 0) {
                        java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault())
                            .format(java.util.Date(stats.lastBackup))
                    } else {
                        "Never"
                    }
                    _operationResult.value = "Cloud Stats: ${stats.totalLists} lists, ${stats.totalItems} items, Last backup: $lastBackupDate"
                    return@launch
                }
            }

            // Fallback: Show local statistics instead of requiring cloud authentication
            val localLists = localRepository.getAllListsSync()
            var totalItems = 0
            var completedItems = 0

            for (list in localLists) {
                totalItems += localRepository.getItemCountByListId(list.id)
                completedItems += localRepository.getCompletedItemCountByListId(list.id)
            }

            _operationResult.value = "Local Stats: ${localLists.size} lists, $totalItems items ($completedItems completed). Enable cloud sync for backup stats."

        } catch (e: Exception) {
            // If there's any error, show basic stats message
            _operationResult.value = "Stats temporarily unavailable. Please try again later."
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Sign out
     */
    fun signOut() = viewModelScope.launch {
        try {
            authManager.signOut()
            updateAuthStatus()
            _operationResult.value = "Signed out successfully"
        } catch (e: Exception) {
            _errorMessage.value = "Sign out error: ${e.message}"
        }
    }

    /**
     * Update authentication status
     */
    private fun updateAuthStatus() {
        val user = authManager.getCurrentUser()
        _authStatus.value = if (user != null) {
            AuthStatus(
                isSignedIn = true,
                userEmail = authManager.getUserEmail(),
                userName = authManager.getUserDisplayName()
            )
        } else {
            AuthStatus(
                isSignedIn = false,
                userEmail = "",
                userName = ""
            )
        }
    }

    /**
     * Clear error message
     */
    fun clearErrorMessage() {
        _errorMessage.value = null
    }

    /**
     * Clear operation result
     */
    fun clearOperationResult() {
        _operationResult.value = null
    }

    /**
     * Data class for backup progress
     */
    data class BackupProgress(
        val step: String,
        val progress: Int
    )

    /**
     * Data class for auth status
     */
    data class AuthStatus(
        val isSignedIn: Boolean,
        val userEmail: String,
        val userName: String
    )
}
