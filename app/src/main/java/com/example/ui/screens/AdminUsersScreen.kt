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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingStateView
import com.example.ui.components.SearchBarField
import com.example.ui.components.StatusBadge
import com.example.ui.components.UserAvatar
import com.example.ui.theme.StatusCancelled
import com.example.ui.theme.StatusConfirmed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUsersScreen(
    usersState: UiState<List<UserProfile>>,
    bookingsState: UiState<List<Booking>>,
    currentAdminId: String,
    isBusy: Boolean,
    onUpdateUserAccess: (user: UserProfile, newRole: String, newStatus: String, onDone: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedUserId by remember { mutableStateOf<String?>(null) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 900.dp).fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Manage Users",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                SearchBarField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search users by name or email"
                )
            }

            when (usersState) {
                is UiState.Loading -> LoadingStateView("Loading registered users...")
                is UiState.Error -> ErrorStateView(usersState.message)
                is UiState.Success -> {
                    val filtered = usersState.data.filter { u ->
                        val q = searchQuery.trim().lowercase()
                        q.isEmpty() ||
                            u.fullName.lowercase().contains(q) ||
                            u.email.lowercase().contains(q)
                    }

                    if (filtered.isEmpty()) {
                        EmptyStateView(
                            title = "No users found",
                            subtitle = "Registered users will appear here.",
                            showIllustration = false,
                            icon = Icons.Filled.Group
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.userId }) { user ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_user_card_${user.userId}")
                                        .clickable { selectedUserId = user.userId },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        UserAvatar(
                                            imageUrl = user.profileImage,
                                            fullName = user.fullName,
                                            sizeDp = 46
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(user.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            StatusBadge(
                                                text = if (user.isAdminUser) "Admin" else "User",
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            StatusBadge(
                                                text = if (user.isSuspended) "Suspended" else "Active",
                                                containerColor = if (user.isSuspended) StatusCancelled.copy(alpha = 0.14f) else StatusConfirmed.copy(alpha = 0.14f),
                                                contentColor = if (user.isSuspended) StatusCancelled else StatusConfirmed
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
    }

    val selectedUser = (usersState as? UiState.Success)?.data
        ?.firstOrNull { it.userId == selectedUserId }

    if (selectedUser != null) {
        val user = selectedUser
        val userBookings = ((bookingsState as? UiState.Success)?.data ?: emptyList())
            .filter { it.userId == user.userId }

        ModalBottomSheet(onDismissRequest = { if (!isBusy) selectedUserId = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UserAvatar(imageUrl = user.profileImage, fullName = user.fullName, sizeDp = 56)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user.fullName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(user.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (user.phoneNumber.isNotBlank()) {
                            Text(user.phoneNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                HorizontalDivider()
                Text("Booking History (${userBookings.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (userBookings.isEmpty()) {
                    Text(
                        text = "No event bookings yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        userBookings.take(5).forEach { booking ->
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
                                        Text(booking.eventName, style = MaterialTheme.typography.titleSmall)
                                        Text("${booking.eventDate} • ${booking.attendeeCount} seat(s)", style = MaterialTheme.typography.bodySmall)
                                    }
                                    BookingStatusBadge(booking.statusEnum)
                                }
                            }
                        }
                    }
                }

                if (user.userId != currentAdminId) {
                    HorizontalDivider()
                    Text("Access Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    val toggledRole = if (user.isAdminUser) "user" else "admin"
                    OutlinedButton(
                        onClick = {
                            onUpdateUserAccess(user, toggledRole, user.accountStatus) {
                                selectedUserId = null
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(if (user.isAdminUser) "Demote to Standard User" else "Promote to Admin")
                    }

                    val toggledStatus = if (user.isSuspended) "active" else "suspended"
                    Button(
                        onClick = {
                            onUpdateUserAccess(user, user.role, toggledStatus) {
                                selectedUserId = null
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (user.isSuspended) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(if (user.isSuspended) "Restore Account Access" else "Suspend User Access")
                    }
                } else {
                    Text(
                        text = "You are viewing your own administrator account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
