package com.rumeth.todolistnew.data.firebase.auth

// Import Firebase Authentication SDK for user authentication
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
// Import coroutines support for async Firebase operations
import kotlinx.coroutines.tasks.await
import android.content.Context

/**
 * Firebase Authentication Manager
 *
 * PURPOSE: Manages all Firebase authentication operations for the Todo app
 *
 * RESPONSIBILITIES:
 * - Handle anonymous user sign-in for Firebase access
 * - Manage user authentication state (signed in/out)
 * - Provide user information for Firebase operations
 * - Handle authentication errors and retries
 *
 * USAGE: Used by CloudSyncViewModel to authenticate users before
 *        performing backup/restore operations with Firebase database
 *
 * Developed by Rumeth Nadawa (rumethnadawa)
 * Current timestamp: 2025-06-22 16:29:15 UTC
 */
class FirebaseAuthManager(private val context: Context) {

    // FIREBASE AUTH INSTANCE: Central Firebase authentication object
    // This handles all authentication operations (sign in, sign out, user state)
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    /**
     * GET CURRENT USER
     *
     * PURPOSE: Retrieves the currently signed-in Firebase user
     * RETURNS: FirebaseUser object if signed in, null if not signed in
     * USAGE: Used to check authentication status and get user details
     */
    fun getCurrentUser(): FirebaseUser? = auth.currentUser

    /**
     * CHECK SIGN-IN STATUS
     *
     * PURPOSE: Determines if a user is currently authenticated with Firebase
     * LOGIC: Returns true if getCurrentUser() returns a user object, false if null
     * USAGE: Used before attempting Firebase operations to ensure authentication
     */
    fun isUserSignedIn(): Boolean = getCurrentUser() != null

    /**
     * ANONYMOUS SIGN-IN WITH RETRY MECHANISM
     *
     * PURPOSE: Authenticates user anonymously with Firebase (no email/password required)
     * RETURNS: Result<FirebaseUser> - Success with user object or Failure with error
     *
     * FLOW:
     * 1. Clear any cached authentication state (fresh start)
     * 2. Attempt anonymous sign-in with Firebase
     * 3. If successful, return the authenticated user
     * 4. If failed, wait 2 seconds and retry once
     * 5. Return detailed error message if both attempts fail
     */
    suspend fun signInAnonymously(): Result<FirebaseUser> {
        return try {
            // STEP 1: Force initialize Firebase and clear cached state
            // This ensures we start with a clean authentication state
            FirebaseAuth.getInstance().apply {
                // Clear any previous authentication session
                signOut()
            }

            // STEP 2: Attempt anonymous sign-in
            // .await() converts Firebase Task to coroutine suspend function
            val result = auth.signInAnonymously().await()

            // STEP 3: Check if sign-in was successful
            result.user?.let {
                // SUCCESS: Return the authenticated user wrapped in Result.success
                Result.success(it)
            } ?: Result.failure(Exception("Anonymous sign-in failed: No user returned"))

        } catch (e: Exception) {
            // STEP 4: RETRY MECHANISM - If first attempt fails, try again
            try {
                // Wait 2 seconds before retry (allows Firebase to reset)
                kotlinx.coroutines.delay(2000)

                // RETRY: Attempt anonymous sign-in again
                val retryResult = auth.signInAnonymously().await()

                // Check retry result
                retryResult.user?.let {
                    // RETRY SUCCESS: Return the authenticated user
                    Result.success(it)
                } ?: Result.failure(Exception("Anonymous sign-in retry failed"))

            } catch (retryException: Exception) {
                // BOTH ATTEMPTS FAILED: Return detailed error message
                Result.failure(Exception("Firebase authentication failed after retry: ${retryException.message}"))
            }
        }
    }

    /**
     * SIGN OUT CURRENT USER
     *
     * PURPOSE: Logs out the current user from Firebase
     * ERROR HANDLING: Silently handles any sign-out errors (non-critical)
     * USAGE: Called before fresh sign-in attempts or when user explicitly signs out
     */
    suspend fun signOut() {
        try {
            // Sign out from Firebase authentication
            auth.signOut()
        } catch (e: Exception) {
            // Handle sign out error silently - not critical for app functionality
            // User can still use local features even if sign-out fails
        }
    }

    /**
     * GET USER ID FOR FIREBASE OPERATIONS
     *
     * PURPOSE: Returns unique user identifier for Firebase database operations
     * LOGIC: Uses actual Firebase UID if authenticated, "anonymous" as fallback
     * USAGE: Used as document/collection identifier in Firebase database
     */
    fun getUserId(): String {
        return getCurrentUser()?.uid ?: "anonymous"
    }

    /**
     * GET USER EMAIL FOR DISPLAY
     *
     * PURPOSE: Returns user email for UI display purposes
     * LOGIC: Uses actual Firebase email if available, placeholder if anonymous
     * USAGE: Displayed in UI to show current user information
     */
    fun getUserEmail(): String {
        return getCurrentUser()?.email ?: "anonymous@todoapp.com"
    }

    /**
     * GET USER DISPLAY NAME FOR UI
     *
     * PURPOSE: Returns user display name for UI presentation
     * LOGIC: Uses actual Firebase display name if available, "Anonymous User" as default
     * USAGE: Shown in UI headers, user profile sections, etc.
     */
    fun getUserDisplayName(): String {
        return getCurrentUser()?.displayName ?: "Anonymous User"
    }
}