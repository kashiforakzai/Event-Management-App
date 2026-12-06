package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.unit.dp
import com.example.model.EventCategory
import com.example.model.EventItem
import com.example.model.UiState
import com.example.ui.components.CategoryChipRow
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.EventListCard
import com.example.ui.components.LoadingStateView
import com.example.ui.components.SearchBarField
import com.example.ui.viewmodel.DateFilter
import com.example.ui.viewmodel.EventSortOption

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    eventsState: UiState<List<EventItem>>,
    searchQuery: String,
    selectedCategory: EventCategory?,
    dateFilter: DateFilter,
    locationFilter: String,
    sortOption: EventSortOption,
    favoriteIds: Set<String>,
    onSearchQueryChange: (String) -> Unit,
    onCategorySelected: (EventCategory?) -> Unit,
    onDateFilterSelected: (DateFilter) -> Unit,
    onLocationFilterChange: (String) -> Unit,
    onSortOptionSelected: (EventSortOption) -> Unit,
    onClearFilters: () -> Unit,
    onOpenEventDetails: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showFilterSheet by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Explore Events",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                SearchBarField(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = "Search by name, topic, or organizer"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showFilterSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("explore_filter_button")
                    ) {
                        Icon(Icons.Filled.FilterList, contentDescription = null)
                        Spacer(modifier = Modifier.padding(4.dp))
                        val activeFilters = (if (dateFilter != DateFilter.All) 1 else 0) +
                            (if (locationFilter.isNotBlank()) 1 else 0)
                        Text(if (activeFilters > 0) "Filters ($activeFilters)" else "Date & Location")
                    }
                    OutlinedButton(
                        onClick = { showSortSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("explore_sort_button")
                    ) {
                        Icon(Icons.Filled.SwapVert, contentDescription = null)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text(sortOption.label, maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            CategoryChipRow(
                selectedCategory = selectedCategory,
                onCategorySelected = onCategorySelected
            )
            Spacer(modifier = Modifier.height(8.dp))

            when (eventsState) {
                is UiState.Loading -> LoadingStateView("Loading events...")
                is UiState.Error -> ErrorStateView(eventsState.message)
                is UiState.Success -> {
                    val events = eventsState.data
                    if (events.isEmpty()) {
                        EmptyStateView(
                            title = "No matching events",
                            subtitle = "Try adjusting your search keywords, date range, or category filters.",
                            actionLabel = "Reset Filters",
                            onAction = onClearFilters
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Text(
                                    text = "${events.size} event${if (events.size == 1) "" else "s"} available",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            items(events, key = { it.eventId }) { event ->
                                EventListCard(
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
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Filter Events", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = {
                        onDateFilterSelected(DateFilter.All)
                        onLocationFilterChange("")
                    }) {
                        Text("Clear")
                    }
                }

                Text("Date", style = MaterialTheme.typography.titleSmall)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(DateFilter.entries) { option ->
                        FilterChip(
                            selected = dateFilter == option,
                            onClick = { onDateFilterSelected(option) },
                            label = { Text(option.label) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }

                Text("Location", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = locationFilter,
                    onValueChange = onLocationFilterChange,
                    label = { Text("City, venue, or online") },
                    leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { showFilterSheet = false },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Apply Filters")
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showSortSheet) {
        ModalBottomSheet(onDismissRequest = { showSortSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Sort Events By", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(4.dp))
                EventSortOption.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = sortOption == option,
                            onClick = {
                                onSortOptionSelected(option)
                                showSortSheet = false
                            }
                        )
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
