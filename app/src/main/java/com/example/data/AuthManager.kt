package com.example.data

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object AuthManager {
    private const val TAG = "Auth"
    const val BOOTSTRAPPED_ADMIN_EMAIL = "khasifkahn23@gmail.com"
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun isValidEmail(email: String): Boolean = EMAIL_REGEX.matches(email.trim())

    fun isPasswordProviderUser(user: FirebaseUser?): Boolean =
        user?.providerData?.any { it.providerId == EmailAuthProvider.PROVIDER_ID } == true

    fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser)
        }
        addAuthStateListener(listener)
        awaitClose { removeAuthStateListener(listener) }
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ) {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(context, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope,
        onAuthCancelled: () -> Unit = {}
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("Google Sign-In configuration missing.")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        scope.launch {
            try {
                val activityContext = context as? Activity ?: context
                val cred = credentialManager.getCredential(activityContext, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onAuthError("Unexpected credential type received.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                onAuthError(mapAuthException(e))
            }
        }
    }

    suspend fun signInWithEmailPassword(
        email: String,
        password: String
    ): Result<FirebaseUser> {
        return try {
            val trimmedEmail = email.trim().lowercase()
            if (!isValidEmail(trimmedEmail)) {
                return Result.failure(IllegalArgumentException("Please enter a valid email address."))
            }
            if (password.isEmpty()) {
                return Result.failure(IllegalArgumentException("Please enter your password."))
            }

            val result = Firebase.auth.signInWithEmailAndPassword(trimmedEmail, password).await()
            val user = result.user
                ?: return Result.failure(IllegalStateException("Authentication succeeded without a user session."))
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Email/Password login failed", e)
            Result.failure(IllegalStateException(mapAuthException(e), e))
        }
    }

    suspend fun registerWithEmailPassword(
        fullName: String,
        email: String,
        password: String,
        userRepository: UserRepository
    ): Result<FirebaseUser> {
        val trimmedName = fullName.trim()
        val trimmedEmail = email.trim().lowercase()

        if (trimmedName.length < 2) {
            return Result.failure(IllegalArgumentException("Please enter your full name (at least 2 characters)."))
        }
        if (!isValidEmail(trimmedEmail)) {
            return Result.failure(IllegalArgumentException("Please enter a valid email address."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters long."))
        }

        return try {
            val authResult = Firebase.auth.createUserWithEmailAndPassword(trimmedEmail, password).await()
            val createdUser = authResult.user
                ?: return Result.failure(IllegalStateException("Account creation did not return a user session."))

            try {
                withContext(NonCancellable) {
                    val profileUpdates = userProfileChangeRequest {
                        displayName = trimmedName
                    }
                    createdUser.updateProfile(profileUpdates).await()
                    val firestoreResult = userRepository.createRegisteredUserProfile(
                        user = createdUser,
                        fullName = trimmedName,
                        email = trimmedEmail
                    )
                    if (firestoreResult.isFailure) {
                        throw firestoreResult.exceptionOrNull()
                            ?: IllegalStateException("Failed to create user profile.")
                    }
                }
                Result.success(createdUser)
            } catch (profileErr: Exception) {
                withContext(NonCancellable) {
                    try {
                        createdUser.delete().await()
                    } catch (_: Exception) {
                        Firebase.auth.signOut()
                    }
                }
                Result.failure(
                    IllegalStateException(
                        profileErr.message ?: "Could not complete registration. Please try again.",
                        profileErr
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Email/Password registration failed", e)
            Result.failure(IllegalStateException(mapAuthException(e), e))
        }
    }

    suspend fun sendPasswordReset(email: String): Result<String> {
        return try {
            val trimmedEmail = email.trim().lowercase()
            if (!isValidEmail(trimmedEmail)) {
                return Result.failure(IllegalArgumentException("Please enter a valid email address."))
            }
            Firebase.auth.sendPasswordResetEmail(trimmedEmail).await()
            Result.success(trimmedEmail)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Password reset failed", e)
            Result.failure(IllegalStateException(mapAuthException(e), e))
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    onSignOutComplete()
                }
            }
        }
    }

    private fun mapAuthException(e: Exception): String {
        val code = (e as? FirebaseAuthException)?.errorCode
        return when (code) {
            "ERROR_INVALID_CREDENTIAL",
            "ERROR_WRONG_PASSWORD",
            "ERROR_USER_NOT_FOUND" -> "Invalid email or password. Please check your credentials and try again."
            "ERROR_INVALID_EMAIL" -> "Please enter a valid email address."
            "ERROR_EMAIL_ALREADY_IN_USE" -> "An account with this email already exists. Try signing in or using Google Sign-In."
            "ERROR_WEAK_PASSWORD" -> "Password is too weak. Please choose at least 6 characters."
            "ERROR_USER_DISABLED" -> "This account has been disabled. Please contact an administrator."
            "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Please wait a moment and try again."
            "ERROR_OPERATION_NOT_ALLOWED" -> "Email/Password sign-in is disabled in Firebase Console for this project. Enable Authentication > Sign-in method > Email/Password, or use Google Sign-In."
            "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" -> "An account already exists with this email under another sign-in method."
            "ERROR_NETWORK_REQUEST_FAILED" -> "Network error. Please check your internet connection and try again."
            else -> e.localizedMessage ?: "Authentication failed. Please try again."
        }
    }
}
