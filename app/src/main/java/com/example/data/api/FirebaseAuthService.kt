package com.example.data.api

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth

sealed class FirebaseUserResult {
    data class Success(val uid: String, val email: String) : FirebaseUserResult()
    data class Failure(val message: String) : FirebaseUserResult()
}

object FirebaseAuthService {
    private const val TAG = "FirebaseAuthService"
    private var isFirebaseInitialized = false
    private var auth: FirebaseAuth? = null

    // For keeping track of run-time configured properties
    var customApiKey: String = ""
    var customProjectId: String = ""
    var customAppId: String = ""

    fun initialize(context: Context): Boolean {
        if (isFirebaseInitialized && auth != null) return true

        try {
            // 1. Try to check if Firebase is already initialized via automatic configuration
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                auth = FirebaseAuth.getInstance()
                isFirebaseInitialized = true
                Log.d(TAG, "Firebase initialized dynamically from default options")
                return true
            }

            // 2. Try to initialize using custom input credentials if supplied
            val key = customApiKey.trim()
            val project = customProjectId.trim()
            val appId = customAppId.trim()

            if (key.isNotEmpty() && project.isNotEmpty() && appId.isNotEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setApiKey(key)
                    .setProjectId(project)
                    .setApplicationId(appId)
                    .build()
                
                FirebaseApp.initializeApp(context.cloneAsInterface() ?: context, options)
                auth = FirebaseAuth.getInstance()
                isFirebaseInitialized = true
                Log.d(TAG, "Firebase successfully initialized programmatically with user-supplied options.")
                return true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Firebase", e)
        }
        return false
    }

    // Helper context clone function to prevent leak warnings
    private fun Context.cloneAsInterface(): Context? {
        return this.applicationContext
    }

    fun isReady(): Boolean {
        return isFirebaseInitialized && auth != null
    }

    fun getAuth(): FirebaseAuth? {
        return auth
    }

    fun signUp(email: String, passwordHashPlain: String, onComplete: (FirebaseUserResult) -> Unit) {
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            onComplete(FirebaseUserResult.Failure("Firebase not initialized. Configure credentials or use local secure database sandbox."))
            return
        }

        try {
            firebaseAuth.createUserWithEmailAndPassword(email, passwordHashPlain)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        val user = task.result?.user
                        if (user != null) {
                            onComplete(FirebaseUserResult.Success(user.uid, user.email ?: email))
                        } else {
                            onComplete(FirebaseUserResult.Failure("Sign up succeeded but user profile was null."))
                        }
                    } else {
                        onComplete(FirebaseUserResult.Failure(task.exception?.localizedMessage ?: "Firebase Sign-Up failed."))
                    }
                }
        } catch (e: Exception) {
            onComplete(FirebaseUserResult.Failure(e.localizedMessage ?: "Unexpected error during Firebase Sign-Up."))
        }
    }

    fun signIn(email: String, passwordHashPlain: String, onComplete: (FirebaseUserResult) -> Unit) {
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            onComplete(FirebaseUserResult.Failure("Firebase not initialized. Configure credentials or use local secure database sandbox."))
            return
        }

        try {
            firebaseAuth.signInWithEmailAndPassword(email, passwordHashPlain)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        val user = task.result?.user
                        if (user != null) {
                            onComplete(FirebaseUserResult.Success(user.uid, user.email ?: email))
                        } else {
                            onComplete(FirebaseUserResult.Failure("Sign in succeeded but user profile was null."))
                        }
                    } else {
                        onComplete(FirebaseUserResult.Failure(task.exception?.localizedMessage ?: "Incorrect email/password or Firebase account not found."))
                    }
                }
        } catch (e: Exception) {
            onComplete(FirebaseUserResult.Failure(e.localizedMessage ?: "Unexpected error during Firebase Sign-In."))
        }
    }

    fun signOut() {
        try {
            auth?.signOut()
        } catch (e: Exception) {
            Log.e(TAG, "Error logging out from Firebase", e)
        }
    }
}
