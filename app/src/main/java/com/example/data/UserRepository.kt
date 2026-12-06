package com.example.data

import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UserRepository(
    private val db: FirebaseFirestore
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observeUserProfile(userId: String): Flow<UserProfile?> {
        if (userId.isBlank()) return flowOf(null)
        val path = "users/$userId"
        return db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.GET, path)
                }
                throw unwrapped
            }
    }

    fun observeIsAdmin(userId: String): Flow<Boolean> {
        if (userId.isBlank()) return flowOf(false)
        val currentUser = auth.currentUser
        val isBootstrapped = currentUser != null &&
            currentUser.uid == userId &&
            currentUser.isEmailVerified &&
            currentUser.email == AuthManager.BOOTSTRAPPED_ADMIN_EMAIL

        val adminDocFlow = db.collection("admins").document(userId)
            .snapshots()
            .map { it.exists() }
            .catch { error ->
                unwrapFirestoreError(error)
                emit(false)
            }

        val profileRoleFlow = observeUserProfile(userId)
            .map { it?.role == "admin" }
            .catch { emit(false) }

        return combine(adminDocFlow, profileRoleFlow) { hasAdminDoc, hasAdminRole ->
            isBootstrapped || hasAdminDoc || hasAdminRole
        }
    }

    suspend fun createRegisteredUserProfile(
        user: FirebaseUser,
        fullName: String,
        email: String
    ): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val trimmedName = fullName.trim()
            val trimmedEmail = email.trim().lowercase()

            require(trimmedName.length in 1..100) { "Full name must be between 1 and 100 characters." }
            require(trimmedEmail.length in 3..150) { "Please enter a valid email address." }

            val isBootstrapped = user.isEmailVerified && user.email == AuthManager.BOOTSTRAPPED_ADMIN_EMAIL
            val userRef = db.collection("users").document(uid)
            val payload = mapOf(
                "userId" to uid,
                "fullName" to trimmedName,
                "email" to trimmedEmail,
                "phoneNumber" to (user.phoneNumber ?: "").take(30),
                "profileImage" to "",
                "role" to if (isBootstrapped) "admin" else "user",
                "accountStatus" to "active",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val isBootstrapped = user.isEmailVerified && user.email == AuthManager.BOOTSTRAPPED_ADMIN_EMAIL
                val fallbackFromEmail = user.email?.substringBefore("@")?.trim()?.takeIf { it.isNotBlank() }
                val fullName = (user.displayName?.trim()?.takeIf { it.isNotBlank() }
                    ?: fallbackFromEmail
                    ?: "Event Guest").take(100)
                val email = (user.email?.trim()?.takeIf { it.length >= 3 } ?: "$uid@user.local").take(150)
                val phone = (user.phoneNumber ?: "").take(30)
                val photo = (user.photoUrl?.toString() ?: "").take(150000)

                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to fullName,
                    "email" to email,
                    "phoneNumber" to phone,
                    "profileImage" to photo,
                    "role" to if (isBootstrapped) "admin" else "user",
                    "accountStatus" to "active",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        userId: String,
        fullName: String,
        phoneNumber: String,
        profileImage: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cannot edit another user's profile." }
            val trimmedName = fullName.trim()
            require(trimmedName.length in 1..100) { "Full name must be between 1 and 100 characters." }
            val trimmedPhone = phoneNumber.trim()
            require(trimmedPhone.length <= 30) { "Phone number is too long." }
            require(profileImage.length <= 150000) { "Profile image exceeds size limit." }

            val updates = mapOf(
                "fullName" to trimmedName,
                "phoneNumber" to trimmedPhone,
                "profileImage" to profileImage,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(userId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAllUsers(): Flow<List<UserProfile>> {
        val path = "users"
        return db.collection("users")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.fullName.lowercase() }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser != null) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                throw unwrapped
            }
    }

    suspend fun updateUserAccess(
        targetUserId: String,
        targetEmail: String,
        newRole: String,
        newStatus: String
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            val adminUid = requireUserId()
            require(newRole == "user" || newRole == "admin") { "Invalid role" }
            require(newStatus == "active" || newStatus == "suspended") { "Invalid account status" }

            val batch = db.batch()
            val userRef = db.collection("users").document(targetUserId)
            batch.update(
                userRef,
                mapOf(
                    "role" to newRole,
                    "accountStatus" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val adminRef = db.collection("admins").document(targetUserId)
            if (newRole == "admin") {
                batch.set(
                    adminRef,
                    mapOf(
                        "email" to targetEmail.take(150),
                        "grantedBy" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.delete(adminRef)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
