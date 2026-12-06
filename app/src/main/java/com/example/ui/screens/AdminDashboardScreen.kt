package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Booking
import com.example.model.BookingStatus
import com.example.model.EventItem
import com.example.model.EventStatus
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingStateView
import com.example.ui.theme.StatusCancelled
import com.example.ui.theme.StatusConfirmed
import com.example.ui.theme.StatusPending
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminDashboardScreen(
    eventsState: UiState<List<EventItem>>,
    bookingsState: UiState<List<Booking>>,
    usersState: UiState<List<UserProfile>>,
    onCreateEvent: () -> Unit,
    onOpenNotifications: () -> Unit,
    onSwitchToUserMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 900.dp).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Admin Dashboard",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Real-time overview of events & registrations",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onSwitchToUserMode,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("switch_to_user_mode")
                    ) {
                        Text("User View")
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onCreateEvent,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_quick_add_event")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("New Event")
                    }
                    OutlinedButton(
                        onClick = onOpenNotifications,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_quick_notify")
                    ) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Send Alert")
                    }
                }
            }

            if (eventsState is UiState.Loading || bookingsState is UiState.Loading || usersState is UiState.Loading) {
                item { LoadingStateView("Loading dashboard metrics...", modifier = Modifier.height(220.dp)) }
            } else if (eventsState is UiState.Error) {
                item { ErrorStateView(eventsState.message) }
            } else {
                val events = (eventsState as? UiState.Success)?.data ?: emptyList()
                val bookings = (bookingsState as? UiState.Success)?.data ?: emptyList()
                val users = (usersState as? UiState.Success)?.data ?: emptyList()

                val activeEvents = events.count { it.statusEnum == EventStatus.Published }
                val upcomingEvents = events.count { it.statusEnum == EventStatus.Published && it.eventDate >= todayStr }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatCard(
                                title = "Total Events",
                                value = events.size.toString(),
                                icon = Icons.Filled.Event,
                                modifier = Modifier.weight(1f)
                            )
                            StatCard(
                                title = "Active Published",
                                value = activeEvents.toString(),
                                icon = Icons.Filled.EventAvailable,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatCard(
                                title = "Upcoming Events",
                                value = upcomingEvents.toString(),
                                icon = Icons.Filled.EventAvailable,
                                modifier = Modifier.weight(1f)
                            )
                            StatCard(
                                title = "Total Users",
                                value = users.size.toString(),
                                icon = Icons.Filled.Group,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        StatCard(
                            title = "Total Bookings",
                            value = bookings.size.toString(),
                            icon = Icons.Filled.ConfirmationNumber,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Booking status breakdown chart
                item {
                    val confirmed = bookings.count { it.statusEnum == BookingStatus.Confirmed }
                    val pending = bookings.count { it.statusEnum == BookingStatus.Pending }
                    val cancelled = bookings.count { it.statusEnum == BookingStatus.Cancelled }
                    val maxCount = maxOf(1, confirmed, pending, cancelled)

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Registrations Breakdown",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            StatusBarRow("Confirmed", confirmed, maxCount, StatusConfirmed)
                            StatusBarRow("Pending", pending, maxCount, StatusPending)
                            StatusBarRow("Cancelled", cancelled, maxCount, StatusCancelled)
                        }
                    }
                }

                // Recent Registrations
                item {
                    Text(
                        text = "Recent Registrations",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (bookings.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = "No registrations yet",
                            subtitle = "Attendee bookings will appear here in real time.",
                            showIllustration = false,
                            icon = Icons.Filled.ConfirmationNumber
                        )
                    }
                } else {
                    items(bookings.take(6), key = { it.bookingId }) { booking ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(booking.userName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${booking.eventName} • ${booking.attendeeCount} seat(s)",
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
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun StatusBarRow(
    label: String,
    count: Int,
    maxCount: Int,
    color: Color
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Text(count.toString(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(10.dp)) {
            drawRoundRect(
                color = trackColor,
                size = size,
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            val fraction = (count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
            if (fraction > 0f) {
                drawRoundRect(
                    color = color,
                    size = Size(width = size.width * fraction, height = size.height),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
    }
}
