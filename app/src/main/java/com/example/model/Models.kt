package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class EventCategory(val label: String) {
    Conferences("Conferences"),
    Workshops("Workshops"),
    Seminars("Seminars"),
    Concerts("Concerts"),
    Sports("Sports"),
    Educational("Educational"),
    Business("Business"),
    Cultural("Cultural"),
    Other("Other");

    companion object {
        fun fromString(raw: String): EventCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) } ?: Other
    }
}

enum class EventStatus(val label: String) {
    Published("Published"),
    Draft("Draft"),
    Cancelled("Cancelled"),
    Completed("Completed");

    companion object {
        fun fromString(raw: String): EventStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: Draft
    }
}

enum class BookingStatus(val label: String) {
    Pending("Pending"),
    Confirmed("Confirmed"),
    Cancelled("Cancelled");

    companion object {
        fun fromString(raw: String): BookingStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: Pending
    }
}

enum class NotificationType(val label: String) {
    NewEvent("New Event"),
    Registration("Registration"),
    Reminder("Reminder"),
    Cancellation("Cancellation"),
    Update("Update"),
    Announcement("Announcement");

    companion object {
        fun fromString(raw: String): NotificationType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: Announcement
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val profileImage: String = "",
    val role: String = "user",
    val accountStatus: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isAdminUser: Boolean
        get() = role == "admin"

    val isSuspended: Boolean
        get() = accountStatus == "suspended"
}

@Keep
@IgnoreExtraProperties
data class EventItem(
    @DocumentId val eventId: String = "",
    val eventName: String = "",
    val description: String = "",
    val imageUrl: String = "",
    val category: String = EventCategory.Conferences.name,
    val eventDate: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val location: String = "",
    val organizerName: String = "",
    val organizerContact: String = "",
    val totalSeats: Long = 50L,
    val availableSeats: Long = 50L,
    val price: Double = 0.0,
    val registrationDeadline: String = "",
    val status: String = EventStatus.Published.name,
    val featured: Boolean = false,
    val registrationCount: Long = 0L,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: EventCategory get() = EventCategory.fromString(category)
    val statusEnum: EventStatus get() = EventStatus.fromString(status)
    val isFree: Boolean get() = price <= 0.0
    val isSoldOut: Boolean get() = availableSeats <= 0L
}

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val bookingId: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val attendeePhone: String = "",
    val notes: String = "",
    val eventId: String = "",
    val eventName: String = "",
    val eventDate: String = "",
    val eventLocation: String = "",
    val attendeeCount: Long = 1L,
    @ServerTimestamp val bookingDate: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val bookingStatus: String = BookingStatus.Confirmed.name
) {
    val statusEnum: BookingStatus get() = BookingStatus.fromString(bookingStatus)
}

@Keep
@IgnoreExtraProperties
data class Favorite(
    @DocumentId val favoriteId: String = "",
    val userId: String = "",
    val eventId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val notificationId: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val eventId: String = "",
    val type: String = NotificationType.Announcement.name,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val typeEnum: NotificationType get() = NotificationType.fromString(type)
}
