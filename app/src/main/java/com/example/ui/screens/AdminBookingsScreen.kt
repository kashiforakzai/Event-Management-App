package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Booking
import com.example.model.BookingStatus
import com.example.model.UiState
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingStateView
import com.example.ui.components.SearchBarField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminBookingsScreen(
    bookingsState: UiState<List<Booking>>,
    isBusy: Boolean,
    onUpdateBookingStatus: (Booking, BookingStatus, onDone: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<BookingStatus?>(null) }
    var selectedBookingId by remember { mutableStateOf<String?>(null) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 900.dp).fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Manage Bookings",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                SearchBarField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search by attendee name, email, or event"
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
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
                    items(BookingStatus.entries) { st ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = if (statusFilter == st) null else st },
                            label = { Text(st.label) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
            }

            when (bookingsState) {
                is UiState.Loading -> LoadingStateView("Loading bookings...")
                is UiState.Error -> ErrorStateView(bookingsState.message)
                is UiState.Success -> {
                    val filtered = bookingsState.data.filter { b ->
                        val q = searchQuery.trim().lowercase()
                        val matchesQuery = q.isEmpty() ||
                            b.userName.lowercase().contains(q) ||
                            b.userEmail.lowercase().contains(q) ||
                            b.eventName.lowercase().contains(q)
                        val matchesStatus = statusFilter == null || b.statusEnum == statusFilter
                        matchesQuery && matchesStatus
                    }

                    if (filtered.isEmpty()) {
                        EmptyStateView(
                            title = "No matching bookings",
                            subtitle = "Registrations matching your filters will appear here.",
                            showIllustration = false,
                            icon = Icons.Filled.ConfirmationNumber
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.bookingId }) { booking ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_booking_card_${booking.bookingId}")
                                        .clickable { selectedBookingId = booking.bookingId },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(booking.userName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            BookingStatusBadge(booking.statusEnum)
                                        }
                                        Text(booking.eventName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = "${booking.userEmail} • ${booking.attendeeCount} seat(s) • ${booking.eventDate}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val selectedBooking = (bookingsState as? UiState.Success)?.data
        ?.firstOrNull { it.bookingId == selectedBookingId }

    if (selectedBooking != null) {
        val booking = selectedBooking
        ModalBottomSheet(onDismissRequest = { if (!isBusy) selectedBookingId = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Manage Registration", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    BookingStatusBadge(booking.statusEnum)
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("User: ${booking.userName} (${booking.userEmail})", style = MaterialTheme.typography.bodyMedium)
                        if (booking.attendeePhone.isNotBlank()) {
                            Text("Phone: ${booking.attendeePhone}", style = MaterialTheme.typography.bodySmall)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text("Event: ${booking.eventName}", style = MaterialTheme.typography.titleSmall)
                        Text("Date: ${booking.eventDate} • ${booking.eventLocation}", style = MaterialTheme.typography.bodySmall)
                        Text("Attendees: ${booking.attendeeCount}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        if (booking.notes.isNotBlank()) {
                            Text("Notes: ${booking.notes}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                if (booking.statusEnum != BookingStatus.Confirmed) {
                    Button(
                        onClick = {
                            onUpdateBookingStatus(booking, BookingStatus.Confirmed) { selectedBookingId = null }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("approve_booking_button")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Approve & Confirm")
                    }
                }

                if (booking.statusEnum != BookingStatus.Pending) {
                    OutlinedButton(
                        onClick = {
                            onUpdateBookingStatus(booking, BookingStatus.Pending) { selectedBookingId = null }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Filled.HourglassTop, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Mark as Pending")
                    }
                }

                if (booking.statusEnum != BookingStatus.Cancelled) {
                    OutlinedButton(
                        onClick = {
                            onUpdateBookingStatus(booking, BookingStatus.Cancelled) { selectedBookingId = null }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_cancel_booking_button")
                    ) {
                        Icon(Icons.Filled.Cancel, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Cancel Registration")
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
