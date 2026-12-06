package com.example.data

import com.example.model.Booking
import com.example.model.BookingStatus
import com.example.model.EventItem
import com.example.model.NotificationType
import com.example.model.UserProfile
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
import kotlin.math.max
import kotlin.math.min

class BookingRepository(
    private val db: FirebaseFirestore
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observeUserBookings(userId: String): Flow<List<Booking>> {
        val path = "bookings"
        return db.collection("bookings")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.bookingDate ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                throw unwrapped
            }
    }

    fun observeAllBookings(): Flow<List<Booking>> {
        val path = "bookings"
        return db.collection("bookings")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.bookingDate ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser != null) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                throw unwrapped
            }
    }

    fun observeEventBookings(eventId: String): Flow<List<Booking>> {
        val path = "bookings"
        return db.collection("bookings")
            .whereEqualTo("eventId", eventId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.bookingDate ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser != null) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                throw unwrapped
            }
    }

    suspend fun registerForEvent(
        user: UserProfile,
        event: EventItem,
        attendeeCount: Long,
        attendeePhone: String,
        notes: String
    ): Result<String> {
        val path = "bookings"
        return try {
            val uid = requireUserId()
            check(user.userId == uid) { "User mismatch." }
            check(!user.isSuspended) { "Your account is currently suspended from creating bookings." }
            require(attendeeCount in 1L..20L) { "Attendee count must be between 1 and 20." }
            require(event.eventId.isNotBlank()) { "Event ID is required." }

            val eventRef = db.collection("events").document(event.eventId)
            val bookingRef = db.collection("bookings").document()
            val notifRef = db.collection("notifications").document()
            val initialStatus = if (event.isFree) BookingStatus.Confirmed else BookingStatus.Pending

            db.runTransaction { tx ->
                val eventSnap = tx.get(eventRef)
                if (!eventSnap.exists()) throw IllegalStateException("Event no longer exists.")
                val status = eventSnap.getString("status") ?: "Draft"
                if (status != "Published") throw IllegalStateException("This event is not open for registration.")

                val deadline = eventSnap.getString("registrationDeadline").orEmpty()
                val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                if (deadline.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) && deadline < todayStr) {
                    throw IllegalStateException("The registration deadline ($deadline) has passed.")
                }

                val avail = eventSnap.getLong("availableSeats") ?: 0L
                val regCount = eventSnap.getLong("registrationCount") ?: 0L
                if (avail < attendeeCount) {
                    throw IllegalStateException("Only $avail seat(s) remaining.")
                }

                tx.update(
                    eventRef,
                    mapOf(
                        "availableSeats" to (avail - attendeeCount),
                        "registrationCount" to (regCount + attendeeCount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val bookingPayload = mapOf(
                    "userId" to uid,
                    "userName" to user.fullName.ifBlank { "Event Guest" }.take(100),
                    "userEmail" to user.email.ifBlank { "$uid@user.local" }.take(150),
                    "attendeePhone" to attendeePhone.trim().take(30),
                    "notes" to notes.trim().take(500),
                    "eventId" to event.eventId,
                    "eventName" to event.eventName.take(120),
                    "eventDate" to event.eventDate.take(30),
                    "eventLocation" to event.location.take(200),
                    "attendeeCount" to attendeeCount,
                    "bookingDate" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "bookingStatus" to initialStatus.name
                )
                tx.set(bookingRef, bookingPayload)

                val notifMessage = if (initialStatus == BookingStatus.Confirmed) {
                    "Your registration for ${event.eventName} ($attendeeCount seat(s)) is confirmed."
                } else {
                    "Your registration for ${event.eventName} ($attendeeCount seat(s)) is pending approval."
                }
                tx.set(
                    notifRef,
                    mapOf(
                        "userId" to uid,
                        "title" to if (initialStatus == BookingStatus.Confirmed) "Registration Confirmed" else "Registration Submitted",
                        "message" to notifMessage.take(1000),
                        "eventId" to event.eventId,
                        "type" to NotificationType.Registration.name,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(bookingRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelBooking(booking: Booking): Result<Unit> {
        val path = "bookings/${booking.bookingId}"
        return try {
            val uid = requireUserId()
            require(booking.bookingId.isNotBlank()) { "Booking ID is missing." }
            val bookingRef = db.collection("bookings").document(booking.bookingId)
            val eventRef = db.collection("events").document(booking.eventId)
            val notifRef = db.collection("notifications").document()

            db.runTransaction { tx ->
                val bSnap = tx.get(bookingRef)
                if (!bSnap.exists()) throw IllegalStateException("Booking not found.")
                if (bSnap.getString("userId") != uid) throw IllegalStateException("Cannot cancel another user's booking.")
                val currentStatus = bSnap.getString("bookingStatus") ?: BookingStatus.Confirmed.name
                if (currentStatus == BookingStatus.Cancelled.name) {
                    throw IllegalStateException("Booking is already cancelled.")
                }

                val eSnap = tx.get(eventRef)
                if (eSnap.exists() && eSnap.getString("status") == "Published") {
                    val totalSeats = eSnap.getLong("totalSeats") ?: booking.attendeeCount
                    val avail = eSnap.getLong("availableSeats") ?: 0L
                    val regCount = eSnap.getLong("registrationCount") ?: 0L
                    tx.update(
                        eventRef,
                        mapOf(
                            "availableSeats" to min(totalSeats, avail + booking.attendeeCount),
                            "registrationCount" to max(0L, regCount - booking.attendeeCount),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    bookingRef,
                    mapOf(
                        "bookingStatus" to BookingStatus.Cancelled.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    notifRef,
                    mapOf(
                        "userId" to uid,
                        "title" to "Booking Cancelled",
                        "message" to "Your registration for ${booking.eventName} has been cancelled.".take(1000),
                        "eventId" to booking.eventId,
                        "type" to NotificationType.Cancellation.name,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateBookingStatus(booking: Booking, newStatus: BookingStatus): Result<Unit> {
        val path = "bookings/${booking.bookingId}"
        return try {
            requireUserId()
            require(booking.bookingId.isNotBlank()) { "Booking ID is missing." }
            val bookingRef = db.collection("bookings").document(booking.bookingId)
            val eventRef = db.collection("events").document(booking.eventId)
            val notifRef = db.collection("notifications").document()

            db.runTransaction { tx ->
                val bSnap = tx.get(bookingRef)
                if (!bSnap.exists()) throw IllegalStateException("Booking not found.")
                val oldStatus = bSnap.getString("bookingStatus") ?: BookingStatus.Pending.name
                if (oldStatus == newStatus.name) return@runTransaction

                val eSnap = tx.get(eventRef)
                if (eSnap.exists()) {
                    val totalSeats = eSnap.getLong("totalSeats") ?: booking.attendeeCount
                    val avail = eSnap.getLong("availableSeats") ?: 0L
                    val regCount = eSnap.getLong("registrationCount") ?: 0L

                    if (oldStatus != BookingStatus.Cancelled.name && newStatus == BookingStatus.Cancelled) {
                        tx.update(
                            eventRef,
                            mapOf(
                                "availableSeats" to min(totalSeats, avail + booking.attendeeCount),
                                "registrationCount" to max(0L, regCount - booking.attendeeCount),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else if (oldStatus == BookingStatus.Cancelled.name && newStatus != BookingStatus.Cancelled) {
                        if (avail < booking.attendeeCount) {
                            throw IllegalStateException("Not enough seats left to reinstate this booking.")
                        }
                        tx.update(
                            eventRef,
                            mapOf(
                                "availableSeats" to (avail - booking.attendeeCount),
                                "registrationCount" to (regCount + booking.attendeeCount),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                tx.update(
                    bookingRef,
                    mapOf(
                        "bookingStatus" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val notifTitle = when (newStatus) {
                    BookingStatus.Confirmed -> "Registration Approved"
                    BookingStatus.Cancelled -> "Registration Cancelled"
                    BookingStatus.Pending -> "Registration Set to Pending"
                }
                val notifType = when (newStatus) {
                    BookingStatus.Confirmed -> NotificationType.Registration
                    BookingStatus.Cancelled -> NotificationType.Cancellation
                    BookingStatus.Pending -> NotificationType.Update
                }
                tx.set(
                    notifRef,
                    mapOf(
                        "userId" to booking.userId,
                        "title" to notifTitle,
                        "message" to "Your booking for ${booking.eventName} is now ${newStatus.label}.".take(1000),
                        "eventId" to booking.eventId,
                        "type" to notifType.name,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
