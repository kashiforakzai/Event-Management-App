package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.EventItem
import com.example.model.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.EventListCard
import com.example.ui.components.LoadingStateView

@Composable
fun FavoritesScreen(
    eventsState: UiState<List<EventItem>>,
    favoriteIds: Set<String>,
    onExploreEvents: () -> Unit,
    onOpenEventDetails: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
            Text(
                text = "Favorites",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
            )

            when (eventsState) {
                is UiState.Loading -> LoadingStateView("Loading saved events...")
                is UiState.Error -> ErrorStateView(eventsState.message)
                is UiState.Success -> {
                    val savedEvents = eventsState.data.filter { favoriteIds.contains(it.eventId) }
                    if (savedEvents.isEmpty()) {
                        EmptyStateView(
                            title = "No saved events yet",
                            subtitle = "Tap the heart icon on any event card to save it for quick access later.",
                            actionLabel = "Browse Events",
                            onAction = onExploreEvents
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(savedEvents, key = { it.eventId }) { event ->
                                EventListCard(
                                    event = event,
                                    isFavorite = true,
                                    onClick = { onOpenEventDetails(event.eventId) },
                                    onFavoriteClick = { onToggleFavorite(event.eventId) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
