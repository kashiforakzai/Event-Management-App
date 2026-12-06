package com.example.data

import com.example.model.EventItem
import com.example.model.EventStatus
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

class EventRepository(
    private val db: FirebaseFirestore
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observePublishedEvents(): Flow<List<EventItem>> {
        val path = "events"
        return db.collection("events")
            .whereEqualTo("status", EventStatus.Published.name)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(EventItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser != null) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                throw unwrapped
            }
    }

    fun observeAllEvents(): Flow<List<EventItem>> {
        val path = "events"
        return db.collection("events")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(EventItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser != null) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                throw unwrapped
            }
    }

    fun observeEvent(eventId: String): Flow<EventItem?> {
        val path = "events/$eventId"
        return db.collection("events").document(eventId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(EventItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser != null) {
                    handleFirestoreError(unwrapped, OperationType.GET, path)
                }
                throw unwrapped
            }
    }

    suspend fun saveEvent(event: EventItem, isNew: Boolean): Result<String> {
        val path = if (isNew) "events" else "events/${event.eventId}"
        return try {
            val uid = requireUserId()
            val name = event.eventName.trim()
            val desc = event.description.trim()
            val location = event.location.trim()
            val orgName = event.organizerName.trim()
            val orgContact = event.organizerContact.trim()
            val eventDate = event.eventDate.trim()
            val startTime = event.startTime.trim()
            val endTime = event.endTime.trim()
            val deadline = event.registrationDeadline.trim()

            require(name.length in 3..120) { "Event name must be 3 to 120 characters." }
            require(desc.length in 1..4000) { "Description is required (max 4000 chars)." }
            require(location.length in 2..200) { "Location must be 2 to 200 characters." }
            require(orgName.length in 2..120) { "Organizer name must be 2 to 120 characters." }
            require(orgContact.length in 2..120) { "Organizer contact must be 2 to 120 characters." }
            require(eventDate.length in 4..30) { "Event date is required." }
            require(startTime.length in 1..30) { "Start time is required." }
            require(endTime.length in 1..30) { "End time is required." }
            require(deadline.length in 4..30) { "Registration deadline is required." }
            require(event.totalSeats in 1L..100000L) { "Total seats must be between 1 and 100,000." }
            require(event.availableSeats in 0L..event.totalSeats) { "Available seats cannot exceed total seats." }
            require(event.price in 0.0..1000000.0) { "Price must be 0 or greater." }
            require(event.imageUrl.length <= 150000) { "Cover image exceeds maximum allowed size." }

            if (isNew) {
                val docRef = db.collection("events").document()
                val payload = mapOf(
                    "eventName" to name,
                    "description" to desc,
                    "imageUrl" to event.imageUrl,
                    "category" to event.category,
                    "eventDate" to eventDate,
                    "startTime" to startTime,
                    "endTime" to endTime,
                    "location" to location,
                    "organizerName" to orgName,
                    "organizerContact" to orgContact,
                    "totalSeats" to event.totalSeats,
                    "availableSeats" to event.availableSeats,
                    "price" to event.price,
                    "registrationDeadline" to deadline,
                    "status" to event.status,
                    "featured" to event.featured,
                    "registrationCount" to 0L,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                require(event.eventId.isNotBlank()) { "Event ID is required for update." }
                val docRef = db.collection("events").document(event.eventId)
                val updates = mapOf(
                    "eventName" to name,
                    "description" to desc,
                    "imageUrl" to event.imageUrl,
                    "category" to event.category,
                    "eventDate" to eventDate,
                    "startTime" to startTime,
                    "endTime" to endTime,
                    "location" to location,
                    "organizerName" to orgName,
                    "organizerContact" to orgContact,
                    "totalSeats" to event.totalSeats,
                    "availableSeats" to event.availableSeats,
                    "price" to event.price,
                    "registrationDeadline" to deadline,
                    "status" to event.status,
                    "featured" to event.featured,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
                Result.success(event.eventId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEventStatus(eventId: String, status: EventStatus): Result<Unit> {
        val path = "events/$eventId"
        return try {
            requireUserId()
            require(eventId.isNotBlank()) { "Event ID cannot be blank." }
            db.collection("events").document(eventId)
                .update(
                    mapOf(
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEvent(eventId: String): Result<Unit> {
        val path = "events/$eventId"
        return try {
            requireUserId()
            require(eventId.isNotBlank()) { "Event ID cannot be blank." }
            db.collection("events").document(eventId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
