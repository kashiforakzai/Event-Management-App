package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BookingRepository
import com.example.data.EventRepository
import com.example.data.NotificationRepository
import com.example.data.UserRepository
import com.example.data.unwrapFirestoreError
import com.example.model.Booking
import com.example.model.BookingStatus
import com.example.model.EventItem
import com.example.model.EventStatus
import com.example.model.NotificationType
import com.example.model.UiState
import com.example.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val eventRepository: EventRepository,
    private val bookingRepository: BookingRepository,
    private val userRepository: UserRepository,
    private val notificationRepository: NotificationRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val allEvents: StateFlow<UiState<List<EventItem>>> =
        eventRepository.observeAllEvents()
            .map<List<EventItem>, UiState<List<EventItem>>> { UiState.Success(it) }
            .catch { error ->
                val rootError = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing all events", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load admin events"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val allBookings: StateFlow<UiState<List<Booking>>> =
        bookingRepository.observeAllBookings()
            .map<List<Booking>, UiState<List<Booking>>> { UiState.Success(it) }
            .catch { error ->
                val rootError = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing all bookings", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load bookings"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val allUsers: StateFlow<UiState<List<UserProfile>>> =
        userRepository.observeAllUsers()
            .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
            .catch { error ->
                val rootError = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing all users", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load users"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun saveEvent(
        event: EventItem,
        isNew: Boolean,
        notifyAllOnPublish: Boolean = false,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            eventRepository.saveEvent(event, isNew)
                .onSuccess { createdOrUpdatedId ->
                    if (notifyAllOnPublish && event.status == EventStatus.Published.name) {
                        val userIds = (allUsers.value as? UiState.Success)?.data
                            ?.map { it.userId }
                            ?: listOf(currentUserId)
                        notificationRepository.sendNotificationToUsers(
                            targetUserIds = userIds,
                            title = if (isNew) "New Event: ${event.eventName}" else "Event Updated: ${event.eventName}",
                            message = "${event.eventDate} • ${event.location}. Check out the latest details and reserve your seat!",
                            eventId = createdOrUpdatedId,
                            type = if (isNew) NotificationType.NewEvent else NotificationType.Update
                        )
                    }
                    _actionMessage.value = if (isNew) "Event saved!" else "Event updated!"
                    onSuccess()
                }
                .onFailure { err ->
                    _actionMessage.value = err.message ?: "Failed to save event."
                }
            _isBusy.value = false
        }
    }

    fun updateEventStatus(eventId: String, status: EventStatus) {
        viewModelScope.launch {
            _isBusy.value = true
            eventRepository.updateEventStatus(eventId, status)
                .onSuccess {
                    _actionMessage.value = "Event status updated to ${status.label}."
                }
                .onFailure { err ->
                    _actionMessage.value = err.message ?: "Failed to update event status."
                }
            _isBusy.value = false
        }
    }

    fun deleteEvent(eventId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            eventRepository.deleteEvent(eventId)
                .onSuccess {
                    _actionMessage.value = "Event deleted."
                    onSuccess()
                }
                .onFailure { err ->
                    _actionMessage.value = err.message ?: "Failed to delete event."
                }
            _isBusy.value = false
        }
    }

    fun updateBookingStatus(booking: Booking, newStatus: BookingStatus, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            bookingRepository.adminUpdateBookingStatus(booking, newStatus)
                .onSuccess {
                    _actionMessage.value = "Booking marked ${newStatus.label}."
                    onSuccess()
                }
                .onFailure { err ->
                    _actionMessage.value = err.message ?: "Failed to update booking."
                }
            _isBusy.value = false
        }
    }

    fun updateUserAccess(
        user: UserProfile,
        newRole: String,
        newStatus: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            userRepository.updateUserAccess(user.userId, user.email, newRole, newStatus)
                .onSuccess {
                    _actionMessage.value = "Updated access for ${user.fullName}."
                    onSuccess()
                }
                .onFailure { err ->
                    _actionMessage.value = err.message ?: "Failed to update user access."
                }
            _isBusy.value = false
        }
    }

    fun sendNotification(
        title: String,
        message: String,
        eventId: String,
        type: NotificationType,
        onlyEventAttendees: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val targets: List<String> = if (onlyEventAttendees && eventId.isNotBlank()) {
                val bookings = (allBookings.value as? UiState.Success)?.data ?: emptyList()
                bookings.filter { it.eventId == eventId && it.bookingStatus != BookingStatus.Cancelled.name }
                    .map { it.userId }
                    .distinct()
            } else {
                val users = (allUsers.value as? UiState.Success)?.data ?: emptyList()
                users.map { it.userId }.distinct()
            }

            if (targets.isEmpty()) {
                _actionMessage.value = "No matching recipients found."
                _isBusy.value = false
                return@launch
            }

            notificationRepository.sendNotificationToUsers(
                targetUserIds = targets,
                title = title,
                message = message,
                eventId = eventId,
                type = type
            ).onSuccess { count ->
                _actionMessage.value = "Notification sent to $count user(s)."
                onSuccess()
            }.onFailure { err ->
                _actionMessage.value = err.message ?: "Failed to send notifications."
            }
            _isBusy.value = false
        }
    }

    private companion object {
        const val TAG = "AdminVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
