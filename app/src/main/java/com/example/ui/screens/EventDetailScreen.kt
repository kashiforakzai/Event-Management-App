package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Booking
import com.example.model.BookingStatus
import com.example.model.EventItem
import com.example.model.EventStatus
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.EventCoverImage
import com.example.ui.components.EventStatusBadge
import com.example.ui.components.LoadingStateView
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatPrice
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailScreen(
    eventState: UiState<EventItem?>,
    userProfile: UserProfile?,
    activeBookingsForEvent: List<Booking>,
    isFavorite: Boolean,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onViewBookings: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRegister: (attendeeCount: Long, phone: String, notes: String, onDone: () -> Unit) -> Unit
) {
    val context = LocalContext.current
    var showRegisterSheet by remember { mutableStateOf(false) }
    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    val event = (eventState as? UiState.Success)?.data
    val isDeadlinePassed = remember(event, todayStr) {
        val d = event?.registrationDeadline.orEmpty()
        d.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) && d < todayStr
    }
    val isPublished = event?.statusEnum == EventStatus.Published
    val canRegister = event != null &&
        isPublished &&
        !isDeadlinePassed &&
        !event.isSoldOut &&
        userProfile != null &&
        !userProfile.isSuspended

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Event Details", maxLines = 1) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (event != null) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("detail_favorite_button")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                                tint = if (isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = {
                                val shareText = "${event.eventName}\n${event.eventDate} • ${event.startTime} - ${event.endTime}\n${event.location}\n${formatPrice(event.price)}"
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, event.eventName)
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Event"))
                            },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("detail_share_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share event")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (event != null) {
                Surface(
                    tonalElevation = 3.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Ticket Price",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatPrice(event.price),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = { showRegisterSheet = true },
                            enabled = canRegister,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(50.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("register_now_button")
                        ) {
                            Icon(Icons.Filled.ConfirmationNumber, contentDescription = null)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = when {
                                    userProfile?.isSuspended == true -> "Account Suspended"
                                    event.statusEnum == EventStatus.Cancelled -> "Event Cancelled"
                                    event.statusEnum == EventStatus.Completed -> "Event Completed"
                                    !isPublished -> "Unavailable"
                                    isDeadlinePassed -> "Registration Closed"
                                    event.isSoldOut -> "Sold Out"
                                    else -> "Register Now"
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (eventState) {
                is UiState.Loading -> LoadingStateView("Loading event details...")
                is UiState.Error -> ErrorStateView(eventState.message)
                is UiState.Success -> {
                    if (event == null) {
                        EmptyStateView(
                            title = "Event not found",
                            subtitle = "This event may have been removed or unpublished.",
                            actionLabel = "Go Back",
                            onAction = onBack
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 800.dp)
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            EventCoverImage(
                                imageUrl = event.imageUrl,
                                contentDescription = event.eventName,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(230.dp)
                                    .clip(RoundedCornerShape(20.dp))
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge(
                                    text = event.categoryEnum.label,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (event.featured) {
                                    StatusBadge(
                                        text = "Featured",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                if (event.statusEnum != EventStatus.Published) {
                                    EventStatusBadge(event.statusEnum)
                                }
                            }

                            Text(
                                text = event.eventName,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )

                            if (activeBookingsForEvent.isNotEmpty()) {
                                val totalSeatsBooked = activeBookingsForEvent.sumOf { it.attendeeCount }
                                val hasConfirmed = activeBookingsForEvent.any { it.statusEnum == BookingStatus.Confirmed }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                            Column {
                                                Text(
                                                    text = if (hasConfirmed) "You are registered" else "Registration pending",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "$totalSeatsBooked seat(s) reserved",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                                )
                                            }
                                        }
                                        TextButton(
                                            onClick = onViewBookings,
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Text("View Ticket")
                                        }
                                    }
                                }
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    DetailInfoRow(
                                        icon = Icons.Filled.CalendarMonth,
                                        label = "Date & Registration Deadline",
                                        value = "${event.eventDate}  (Register by ${event.registrationDeadline})"
                                    )
                                    DetailInfoRow(
                                        icon = Icons.Filled.Schedule,
                                        label = "Time",
                                        value = "${event.startTime} – ${event.endTime}"
                                    )
                                    DetailInfoRow(
                                        icon = Icons.Filled.LocationOn,
                                        label = "Location",
                                        value = event.location
                                    )
                                    DetailInfoRow(
                                        icon = Icons.Filled.Person,
                                        label = "Organizer",
                                        value = "${event.organizerName} • ${event.organizerContact}"
                                    )
                                }
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.EventSeat,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.tertiary
                                            )
                                            Text("Seat Availability", style = MaterialTheme.typography.titleSmall)
                                        }
                                        Text(
                                            text = "${event.availableSeats} / ${event.totalSeats} open",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                    val fillFraction = if (event.totalSeats > 0) {
                                        (event.totalSeats - event.availableSeats).toFloat() / event.totalSeats.toFloat()
                                    } else 0f
                                    LinearProgressIndicator(
                                        progress = { fillFraction.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "About This Event",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = event.description,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showRegisterSheet && event != null && userProfile != null) {
        var attendeeCount by remember { mutableLongStateOf(1L) }
        var phone by remember { mutableStateOf(userProfile.phoneNumber) }
        var notes by remember { mutableStateOf("") }
        var reviewStep by remember { mutableStateOf(false) }

        val maxSelectable = minOf(20L, event.availableSeats).coerceAtLeast(1L)

        ModalBottomSheet(onDismissRequest = { if (!isSubmitting) showRegisterSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = if (reviewStep) "Review Registration" else "Event Registration",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                if (!reviewStep) {
                    Text(
                        text = event.eventName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Number of Attendees", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Max $maxSelectable seats per booking",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { if (attendeeCount > 1) attendeeCount-- },
                                enabled = attendeeCount > 1,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease attendees")
                            }
                            Text(
                                text = attendeeCount.toString(),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedButton(
                                onClick = { if (attendeeCount < maxSelectable) attendeeCount++ },
                                enabled = attendeeCount < maxSelectable,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase attendees")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { if (it.length <= 30) phone = it },
                        label = { Text("Contact Phone Number") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { if (it.length <= 500) notes = it },
                        label = { Text("Special Requests / Notes (optional)") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = { reviewStep = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("review_registration_button")
                    ) {
                        Text("Review Details")
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReviewLine("Event", event.eventName)
                            ReviewLine("Date & Time", "${event.eventDate} • ${event.startTime}")
                            ReviewLine("Location", event.location)
                            ReviewLine("Attendee Name", userProfile.fullName)
                            ReviewLine("Seats", "$attendeeCount attendee(s)")
                            if (phone.isNotBlank()) ReviewLine("Phone", phone)
                            if (notes.isNotBlank()) ReviewLine("Notes", notes)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            ReviewLine(
                                "Total Due",
                                if (event.isFree) "Free" else "${formatPrice(event.price * attendeeCount)} (Pay at venue)"
                            )
                            ReviewLine(
                                "Initial Status",
                                if (event.isFree) "Confirmed immediately" else "Pending organizer confirmation"
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { reviewStep = false },
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(52.dp)
                        ) {
                            Text("Edit")
                        }
                        Button(
                            onClick = {
                                onRegister(attendeeCount, phone, notes) {
                                    showRegisterSheet = false
                                }
                            },
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1.4f).height(52.dp).testTag("confirm_registration_button")
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Confirm Registration")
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
private fun DetailInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ReviewLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}
