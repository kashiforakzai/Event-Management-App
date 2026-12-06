package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Unpublished
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Booking
import com.example.model.EventItem
import com.example.model.EventStatus
import com.example.model.UiState
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.EventCoverImage
import com.example.ui.components.EventStatusBadge
import com.example.ui.components.LoadingStateView
import com.example.ui.components.SearchBarField
import com.example.ui.components.formatPrice

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminManageEventsScreen(
    eventsState: UiState<List<EventItem>>,
    bookingsState: UiState<List<Booking>>,
    isBusy: Boolean,
    onAddEvent: () -> Unit,
    onEditEvent: (String) -> Unit,
    onUpdateEventStatus: (String, EventStatus) -> Unit,
    onDeleteEvent: (String, onDone: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<EventStatus?>(null) }
    var selectedEventId by remember { mutableStateOf<String?>(null) }
    var showRegistrationsForEvent by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val selectedEvent = (eventsState as? UiState.Success)?.data?.firstOrNull { it.eventId == selectedEventId }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddEvent,
                modifier = Modifier.testTag("admin_add_event_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add New Event")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.widthIn(max = 900.dp).fillMaxSize()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Manage Events",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    SearchBarField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search events by name or location"
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = statusFilter == null,
                            onClick = { statusFilter = null },
                            label = { Text("All") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                    items(EventStatus.entries) { status ->
                        FilterChip(
                            selected = statusFilter == status,
                            onClick = { statusFilter = if (statusFilter == status) null else status },
                            label = { Text(status.label) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                when (eventsState) {
                    is UiState.Loading -> LoadingStateView("Loading events...")
                    is UiState.Error -> ErrorStateView(eventsState.message)
                    is UiState.Success -> {
                        val filtered = eventsState.data.filter { event ->
                            val q = searchQuery.trim().lowercase()
                            val matchQuery = q.isEmpty() || event.eventName.lowercase().contains(q) ||
                                event.location.lowercase().contains(q)
                            val matchStatus = statusFilter == null || event.statusEnum == statusFilter
                            matchQuery && matchStatus
                        }

                        if (filtered.isEmpty()) {
                            EmptyStateView(
                                title = "No events found",
                                subtitle = "Tap + to create and publish a new event.",
                                actionLabel = "Create Event",
                                onAction = onAddEvent
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(filtered, key = { it.eventId }) { event ->
                                    AdminEventRowCard(
                                        event = event,
                                        onClick = {
                                            confirmDelete = false
                                            showRegistrationsForEvent = false
                                            selectedEventId = event.eventId
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedEvent != null) {
        val event = selectedEvent
        val eventBookings = ((bookingsState as? UiState.Success)?.data ?: emptyList())
            .filter { it.eventId == event.eventId }

        ModalBottomSheet(onDismissRequest = { if (!isBusy) selectedEventId = null }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = event.eventName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    EventStatusBadge(event.statusEnum)
                }
                Text(
                    text = "${event.eventDate} • ${event.location} • ${event.availableSeats}/${event.totalSeats} seats left",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (showRegistrationsForEvent) {
                    HorizontalDivider()
                    Text(
                        text = "Event Registrations (${eventBookings.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (eventBookings.isEmpty()) {
                        Text(
                            text = "No users have registered for this event yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            eventBookings.take(8).forEach { booking ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(booking.userName, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = "${booking.userEmail} • ${booking.attendeeCount} seat(s)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        BookingStatusBadge(booking.statusEnum)
                                    }
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showRegistrationsForEvent = false },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Back to Actions")
                    }
                } else {
                    Button(
                        onClick = {
                            val id = event.eventId
                            selectedEventId = null
                            onEditEvent(id)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_edit_event_action")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Edit Event Details")
                    }

                    OutlinedButton(
                        onClick = { showRegistrationsForEvent = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Filled.Group, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("View Registrations (${eventBookings.size})")
                    }

                    val nextStatus = if (event.statusEnum == EventStatus.Published) EventStatus.Draft else EventStatus.Published
                    OutlinedButton(
                        onClick = {
                            onUpdateEventStatus(event.eventId, nextStatus)
                            selectedEventId = null
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(
                            if (nextStatus == EventStatus.Published) Icons.Filled.Publish else Icons.Filled.Unpublished,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(if (nextStatus == EventStatus.Published) "Publish Event" else "Unpublish (Move to Draft)")
                    }

                    if (!confirmDelete) {
                        OutlinedButton(
                            onClick = { confirmDelete = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Delete Event")
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Delete \"${event.eventName}\" permanently? This cannot be undone.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = { confirmDelete = false }, modifier = Modifier.weight(1f)) {
                                        Text("Cancel")
                                    }
                                    Button(
                                        onClick = {
                                            onDeleteEvent(event.eventId) {
                                                selectedEventId = null
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Delete")
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun AdminEventRowCard(
    event: EventItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_event_card_${event.eventId}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EventCoverImage(
                imageUrl = event.imageUrl,
                contentDescription = event.eventName,
                modifier = Modifier.size(82.dp).clip(RoundedCornerShape(12.dp))
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = event.categoryEnum.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    EventStatusBadge(event.statusEnum)
                }
                Text(
                    text = event.eventName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${event.eventDate} • ${event.location}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${formatPrice(event.price)} • ${event.availableSeats}/${event.totalSeats} seats left",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
