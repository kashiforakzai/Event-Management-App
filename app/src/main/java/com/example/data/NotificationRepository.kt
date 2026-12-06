package com.example.data

import com.example.model.AppNotification
import com.example.model.NotificationType
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class NotificationRepository(
    private val db: FirebaseFirestore
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observeUserNotifications(userId: String): Flow<List<AppNotification>> {
        val path = "notifications"
        return db.collection("notifications")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                throw unwrapped
            }
    }

    suspend fun markAsRead(notificationId: String): Result<Unit> {
        val path = "notifications/$notificationId"
        return try {
            requireUserId()
            require(notificationId.isNotBlank())
            db.collection("notifications").document(notificationId)
                .update(mapOf("read" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllAsRead(notifications: List<AppNotification>): Result<Unit> {
        val path = "notifications"
        return try {
            requireUserId()
            val unread = notifications.filter { !it.read && it.notificationId.isNotBlank() }
            unread.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { item ->
                    batch.update(
                        db.collection("notifications").document(item.notificationId),
                        mapOf("read" to true)
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendNotificationToUsers(
        targetUserIds: List<String>,
        title: String,
        message: String,
        eventId: String,
        type: NotificationType
    ): Result<Int> {
        val path = "notifications"
        return try {
            requireUserId()
            val cleanTitle = title.trim()
            val cleanMessage = message.trim()
            require(cleanTitle.length in 1..120) { "Title must be 1 to 120 characters." }
            require(cleanMessage.length in 1..1000) { "Message must be 1 to 1000 characters." }

            val distinctUsers = targetUserIds.filter { it.isNotBlank() }.distinct()
            if (distinctUsers.isEmpty()) return Result.success(0)

            distinctUsers.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { targetUid ->
                    val ref = db.collection("notifications").document()
                    val payload = mapOf(
                        "userId" to targetUid,
                        "title" to cleanTitle,
                        "message" to cleanMessage,
                        "eventId" to eventId.trim().take(128),
                        "type" to type.name,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(ref, payload)
                }
                batch.commit().await()
            }
            Result.success(distinctUsers.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
