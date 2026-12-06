package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import com.example.model.EventItem
import com.example.model.NotificationType
import com.example.model.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminNotificationsScreen(
    eventsState: UiState<List<EventItem>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSendNotification: (
        title: String,
        message: String,
        eventId: String,
        type: NotificationType,
        onlyAttendees: Boolean,
        onDone: () -> Unit
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(NotificationType.Announcement) }
    var selectedEventId by remember { mutableStateOf("") }
    var onlyEventAttendees by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val events = (eventsState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Send Notifications") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Audience",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(
                    contentPadding = PaddingValues(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = !onlyEventAttendees,
                            onClick = { onlyEventAttendees = false },
                            label = { Text("All Users") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                    item {
                        FilterChip(
                            selected = onlyEventAttendees,
                            onClick = { onlyEventAttendees = true },
                            label = { Text("Event Attendees Only") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                Text(
                    text = if (onlyEventAttendees) "Select Target Event *" else "Link Event (Optional)",
                    style = MaterialTheme.typography.titleSmall
                )
                LazyRow(
                    contentPadding = PaddingValues(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!onlyEventAttendees) {
                        item {
                            FilterChip(
                                selected = selectedEventId.isEmpty(),
                                onClick = { selectedEventId = "" },
                                label = { Text("General") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }
                    items(events, key = { it.eventId }) { event ->
                        FilterChip(
                            selected = selectedEventId == event.eventId,
                            onClick = { selectedEventId = event.eventId },
                            label = { Text(event.eventName) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                Text("Notification Type", style = MaterialTheme.typography.titleSmall)
                LazyRow(
                    contentPadding = PaddingValues(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(NotificationType.entries) { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Notification Title *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_notif_title_input")
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = { if (it.length <= 1000) message = it },
                    label = { Text("Message *") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_notif_message_input")
                )

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = {
                        when {
                            title.trim().isEmpty() -> validationError = "Please enter a notification title."
                            message.trim().isEmpty() -> validationError = "Please enter a message."
                            onlyEventAttendees && selectedEventId.isBlank() -> validationError = "Select an event to notify its attendees."
                            else -> {
                                validationError = null
                                onSendNotification(
                                    title,
                                    message,
                                    selectedEventId,
                                    selectedType,
                                    onlyEventAttendees
                                ) {
                                    title = ""
                                    message = ""
                                    onBack()
                                }
                            }
                        }
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("send_notification_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Send Notification")
                    }
                }
            }
        }
    }
}
