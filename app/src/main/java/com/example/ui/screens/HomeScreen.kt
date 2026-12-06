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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.EventCategory
import com.example.model.EventItem
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.EventListCard
import com.example.ui.components.FeaturedEventCard
import com.example.ui.components.LoadingStateView
import com.example.ui.components.UserAvatar

@Composable
fun HomeScreen(
    userProfile: UserProfile?,
    eventsState: UiState<List<EventItem>>,
    favoriteIds: Set<String>,
    unreadNotificationsCount: Int,
    isAdmin: Boolean,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenExplore: (initialQuery: String, initialCategory: EventCategory?) -> Unit,
    onOpenEventDetails: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSwitchToAdminMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<EventCategory?>(null) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Top Greeting & Avatar + Notifications
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f).clickable(onClick = onOpenProfile)
                    ) {
                        UserAvatar(
                            imageUrl = userProfile?.profileImage.orEmpty(),
                            fullName = userProfile?.fullName.orEmpty(),
                            sizeDp = 46
                        )
                        Column {
                            Text(
                                text = "Welcome back,",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = userProfile?.fullName?.ifBlank { "Guest" } ?: "Guest",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isAdmin) {
                            TextButton(
                                onClick = onSwitchToAdminMode,
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("home_admin_switch")
                            ) {
                                Text("Admin")
                            }
                        }
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("notifications_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadNotificationsCount > 0) {
                                        Badge {
                                            Text(
                                                text = if (unreadNotificationsCount > 9) "9+" else unreadNotificationsCount.toString()
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = "Notifications"
                                )
                            }
                        }
                    }
                }
            }

            // Search Bar Trigger
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("home_search_bar")
                        .clickable { onOpenExplore("", selectedCategory) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search events",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Search conferences, workshops, concerts...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Event Categories
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Categories",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    CategoryChipRow(
                        selectedCategory = selectedCategory,
                        onCategorySelected = { selectedCategory = it }
                    )
                }
            }

            when (eventsState) {
                is UiState.Loading -> {
                    item { LoadingStateView(message = "Loading upcoming events...", modifier = Modifier.height(260.dp)) }
                }
                is UiState.Error -> {
                    item { ErrorStateView(message = eventsState.message) }
                }
                is UiState.Success -> {
                    val allPublished = eventsState.data
                    val filtered = if (selectedCategory == null) {
                        allPublished
                    } else {
                        allPublished.filter { it.categoryEnum == selectedCategory }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = if (selectedCategory == null) "No events published yet" else "No ${selectedCategory?.label} events",
                                subtitle = if (isAdmin) {
                                    "Switch to Admin mode to publish your first event."
                                } else {
                                    "New events will appear here as soon as organizers publish them."
                                },
                                actionLabel = if (selectedCategory != null) "Show All Categories" else if (isAdmin) "Open Admin Panel" else null,
                                onAction = {
                                    if (selectedCategory != null) selectedCategory = null
                                    else if (isAdmin) onSwitchToAdminMode()
                                }
                            )
                        }
                    } else {
                        val featured = filtered.filter { it.featured }.ifEmpty { filtered.take(4) }
                        val upcoming = filtered.sortedBy { it.eventDate }.take(5)
                        val popular = filtered.sortedByDescending { it.registrationCount }.take(5)
                        val recentlyAdded = filtered.take(5)

                        // Featured Events
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SectionHeader(
                                    title = "Featured Events",
                                    actionLabel = "View All",
                                    onAction = { onOpenExplore("", selectedCategory) }
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(featured, key = { "feat_${it.eventId}" }) { event ->
                                        FeaturedEventCard(
                                            event = event,
                                            isFavorite = favoriteIds.contains(event.eventId),
                                            onClick = { onOpenEventDetails(event.eventId) },
                                            onFavoriteClick = { onToggleFavorite(event.eventId) }
                                        )
                                    }
                                }
                            }
                        }

                        // Upcoming Events
                        item {
                            SectionHeader(
                                title = "Upcoming Events",
                                actionLabel = "Explore",
                                onAction = { onOpenExplore("", selectedCategory) }
                            )
                        }
                        items(upcoming, key = { "up_${it.eventId}" }) { event ->
                            EventListCard(
                                event = event,
                                isFavorite = favoriteIds.contains(event.eventId),
                                onClick = { onOpenEventDetails(event.eventId) },
                                onFavoriteClick = { onToggleFavorite(event.eventId) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }

                        // Popular Events
                        if (popular.isNotEmpty()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SectionHeader(
                                        title = "Popular Events",
                                        actionLabel = "See More",
                                        onAction = { onOpenExplore("", selectedCategory) }
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(popular, key = { "pop_${it.eventId}" }) { event ->
                                            FeaturedEventCard(
                                                event = event,
                                                isFavorite = favoriteIds.contains(event.eventId),
                                                onClick = { onOpenEventDetails(event.eventId) },
                                                onFavoriteClick = { onToggleFavorite(event.eventId) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Recently Added Events
                        item {
                            SectionHeader(
                                title = "Recently Added",
                                actionLabel = null,
                                onAction = null
                            )
                        }
                        items(recentlyAdded, key = { "rec_${it.eventId}" }) { event ->
                            EventListCard(
                                event = event,
                                isFavorite = favoriteIds.contains(event.eventId),
                                onClick = { onOpenEventDetails(event.eventId) },
                                onFavoriteClick = { onToggleFavorite(event.eventId) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }

                        // View All Events CTA
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Button(
                                    onClick = { onOpenExplore("", selectedCategory) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("view_all_events_button")
                                ) {
                                    Text("View All Events")
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(actionLabel)
            }
        }
    }
}
