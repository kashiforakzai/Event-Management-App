package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BookingRepository
import com.example.data.EventRepository
import com.example.data.FavoriteRepository
import com.example.data.unwrapFirestoreError
import com.example.model.Booking
import com.example.model.EventCategory
import com.example.model.EventItem
import com.example.model.Favorite
import com.example.model.UiState
import com.example.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class DateFilter(val label: String) {
    All("All Dates"),
    Today("Today"),
    ThisWeek("This Week"),
    ThisMonth("This Month")
}

enum class EventSortOption(val label: String) {
    Upcoming("Upcoming Date"),
    Popular("Most Popular"),
    PriceLowToHigh("Price: Low to High"),
    Newest("Recently Added")
}

class UserEventsViewModel(
    private val eventRepository: EventRepository,
    private val bookingRepository: BookingRepository,
    private val favoriteRepository: FavoriteRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<EventCategory?>(null)
    val selectedCategory: StateFlow<EventCategory?> = _selectedCategory.asStateFlow()

    private val _dateFilter = MutableStateFlow(DateFilter.All)
    val dateFilter: StateFlow<DateFilter> = _dateFilter.asStateFlow()

    private val _locationFilter = MutableStateFlow("")
    val locationFilter: StateFlow<String> = _locationFilter.asStateFlow()

    private val _sortOption = MutableStateFlow(EventSortOption.Upcoming)
    val sortOption: StateFlow<EventSortOption> = _sortOption.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    fun observeEventById(eventId: String): kotlinx.coroutines.flow.Flow<UiState<EventItem?>> =
        eventRepository.observeEvent(eventId)
            .map<EventItem?, UiState<EventItem?>> { UiState.Success(it) }
            .catch { error ->
                val rootError = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing event $eventId", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load event"))
            }

    val publishedEvents: StateFlow<UiState<List<EventItem>>> =
        eventRepository.observePublishedEvents()
            .map<List<EventItem>, UiState<List<EventItem>>> { UiState.Success(it) }
            .catch { error ->
                val rootError = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing published events", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load events"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val userBookings: StateFlow<UiState<List<Booking>>> =
        bookingRepository.observeUserBookings(currentUserId)
            .map<List<Booking>, UiState<List<Booking>>> { UiState.Success(it) }
            .catch { error ->
                val rootError = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing user bookings", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load bookings"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val favoriteIds: StateFlow<Set<String>> =
        favoriteRepository.observeUserFavorites(currentUserId)
            .map { list: List<Favorite> -> list.map { it.eventId }.toSet() }
            .catch { error ->
                unwrapFirestoreError(error)
                emit(emptySet())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptySet()
            )

    val filteredEvents: StateFlow<UiState<List<EventItem>>> =
        combine(
            publishedEvents,
            _searchQuery,
            _selectedCategory,
            _dateFilter,
            _locationFilter,
            _sortOption
        ) { args ->
            @Suppress("UNCHECKED_CAST")
            val eventsState = args[0] as UiState<List<EventItem>>
            val query = (args[1] as String).trim().lowercase()
            val category = args[2] as EventCategory?
            val dateFilter = args[3] as DateFilter
            val location = (args[4] as String).trim().lowercase()
            val sort = args[5] as EventSortOption

            when (eventsState) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> eventsState
                is UiState.Success -> {
                    val filtered = eventsState.data.filter { event ->
                        val matchesQuery = query.isEmpty() ||
                            event.eventName.lowercase().contains(query) ||
                            event.description.lowercase().contains(query) ||
                            event.organizerName.lowercase().contains(query)
                        val matchesCategory = category == null || event.categoryEnum == category
                        val matchesLocation = location.isEmpty() || event.location.lowercase().contains(location)
                        val matchesDate = matchesDateFilter(event.eventDate, dateFilter)
                        matchesQuery && matchesCategory && matchesLocation && matchesDate
                    }
                    val sorted = when (sort) {
                        EventSortOption.Upcoming -> filtered.sortedBy { it.eventDate }
                        EventSortOption.Popular -> filtered.sortedByDescending { it.registrationCount }
                        EventSortOption.PriceLowToHigh -> filtered.sortedBy { it.price }
                        EventSortOption.Newest -> filtered
                    }
                    UiState.Success(sorted)
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategory(category: EventCategory?) {
        _selectedCategory.value = category
    }

    fun setDateFilter(filter: DateFilter) {
        _dateFilter.value = filter
    }

    fun setLocationFilter(location: String) {
        _locationFilter.value = location
    }

    fun setSortOption(option: EventSortOption) {
        _sortOption.value = option
    }

    fun clearFilters() {
        _searchQuery.value = ""
        _selectedCategory.value = null
        _dateFilter.value = DateFilter.All
        _locationFilter.value = ""
        _sortOption.value = EventSortOption.Upcoming
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun toggleFavorite(eventId: String) {
        val currentlyFav = favoriteIds.value.contains(eventId)
        viewModelScope.launch {
            favoriteRepository.toggleFavorite(eventId, currentlyFav)
                .onSuccess { nowFav ->
                    _actionMessage.value = if (nowFav) "Added to favorites." else "Removed from favorites."
                }
                .onFailure { err ->
                    _actionMessage.value = err.message ?: "Failed to update favorite."
                }
        }
    }

    fun registerForEvent(
        user: UserProfile,
        event: EventItem,
        attendeeCount: Long,
        phone: String,
        notes: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            bookingRepository.registerForEvent(user, event, attendeeCount, phone, notes)
                .onSuccess {
                    _actionMessage.value = if (event.isFree) {
                        "Registration confirmed!"
                    } else {
                        "Registration submitted! Pending confirmation."
                    }
                    onSuccess()
                }
                .onFailure { err ->
                    _actionMessage.value = err.message ?: "Registration failed."
                }
            _isSubmitting.value = false
        }
    }

    fun cancelBooking(booking: Booking, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmitting.value = true
            bookingRepository.cancelBooking(booking)
                .onSuccess {
                    _actionMessage.value = "Registration cancelled."
                    onSuccess()
                }
                .onFailure { err ->
                    _actionMessage.value = err.message ?: "Could not cancel registration."
                }
            _isSubmitting.value = false
        }
    }

    private fun matchesDateFilter(dateStr: String, filter: DateFilter): Boolean {
        if (filter == DateFilter.All) return true
        val parsed = try {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(dateStr)
        } catch (_: Exception) {
            null
        } ?: return true

        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val target = Calendar.getInstance().apply {
            time = parsed
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.before(today)) return false

        return when (filter) {
            DateFilter.All -> true
            DateFilter.Today -> target.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                target.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
            DateFilter.ThisWeek -> {
                val endOfWeek = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 7) }
                !target.after(endOfWeek)
            }
            DateFilter.ThisMonth -> {
                target.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                    target.get(Calendar.MONTH) == today.get(Calendar.MONTH)
            }
        }
    }

    private companion object {
        const val TAG = "UserEventsVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
