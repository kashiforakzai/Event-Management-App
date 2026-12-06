package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.AuthManager
import com.example.data.AuthManager.authStateFlow
import com.example.data.BookingRepository
import com.example.data.EventRepository
import com.example.data.FavoriteRepository
import com.example.data.NotificationRepository
import com.example.data.ThemePreferences
import com.example.data.UserRepository
import com.example.model.BookingStatus
import com.example.model.UiState
import com.example.ui.screens.AdminBookingsScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AdminEventFormScreen
import com.example.ui.screens.AdminManageEventsScreen
import com.example.ui.screens.AdminNotificationsScreen
import com.example.ui.screens.AdminUsersScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.EventDetailScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyBookingsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RegisterScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.EventManagementTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.UserEventsViewModel
import com.example.ui.viewmodel.UserSessionViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val EXPLORE = "explore"
    const val BOOKINGS = "bookings"
    const val FAVORITES = "favorites"
    const val PROFILE = "profile"
    const val NOTIFICATIONS = "notifications"
    const val EVENT_DETAIL = "event_detail/{eventId}"
    fun eventDetail(eventId: String) = "event_detail/$eventId"

    const val ADMIN_DASHBOARD = "admin_dashboard"
    const val ADMIN_EVENTS = "admin_events"
    const val ADMIN_BOOKINGS = "admin_bookings"
    const val ADMIN_USERS = "admin_users"
    const val ADMIN_PROFILE = "admin_profile"
    const val ADMIN_NOTIFICATIONS = "admin_notifications"
    const val ADMIN_EVENT_FORM = "admin_event_form?eventId={eventId}"
    fun adminEventForm(eventId: String? = null) =
        if (eventId.isNullOrBlank()) "admin_event_form" else "admin_event_form?eventId=$eventId"
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val savedDarkMode by ThemePreferences.observeDarkMode(context)
                .collectAsStateWithLifecycle(initialValue = null)
            val isDarkTheme = savedDarkMode ?: isSystemInDarkTheme()

            LaunchedEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            EventManagementTheme(darkTheme = isDarkTheme) {
                AppContent(
                    isDarkTheme = isDarkTheme,
                    onSelectDarkMode = { dark ->
                        scope.launch { ThemePreferences.setDarkMode(context, dark) }
                    }
                )
            }
        }
    }
}

@Composable
fun AppContent(
    isDarkTheme: Boolean = isSystemInDarkTheme(),
    onSelectDarkMode: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    var splashCompleted by remember { mutableStateOf(false) }
    var showRegisterScreen by remember { mutableStateOf(false) }
    var isCompletingRegistration by remember { mutableStateOf(false) }
    val userRepository = remember(context) {
        val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        UserRepository(db)
    }
    val currentUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    if (!splashCompleted) {
        SplashScreen(onSplashFinished = { splashCompleted = true })
    } else {
        val user = currentUser
        if (user == null || isCompletingRegistration) {
            if (showRegisterScreen) {
                RegisterScreen(
                    userRepository = userRepository,
                    onRegistrationBusyChange = { isCompletingRegistration = it },
                    onAuthSuccess = { showRegisterScreen = false },
                    onBackToLogin = { showRegisterScreen = false }
                )
            } else {
                AuthScreen(
                    onNavigateToRegister = { showRegisterScreen = true },
                    onAuthSuccess = { showRegisterScreen = false }
                )
            }
        } else {
            key(user.uid) {
                AuthenticatedAppShell(
                    firebaseUser = user,
                    isDarkTheme = isDarkTheme,
                    onSelectDarkMode = onSelectDarkMode
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    firebaseUser: FirebaseUser,
    isDarkTheme: Boolean,
    onSelectDarkMode: (Boolean) -> Unit
) {
    val uid = firebaseUser.uid
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val sessionViewModel: UserSessionViewModel = viewModel(
        key = "session_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                UserSessionViewModel(
                    userRepository = UserRepository(db),
                    notificationRepository = NotificationRepository(db),
                    currentUserId = uid,
                    firebaseUser = firebaseUser
                )
            }
        }
    )

    val eventsViewModel: UserEventsViewModel = viewModel(
        key = "events_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                UserEventsViewModel(
                    eventRepository = EventRepository(db),
                    bookingRepository = BookingRepository(db),
                    favoriteRepository = FavoriteRepository(db),
                    currentUserId = uid
                )
            }
        }
    )

    val isAdmin by sessionViewModel.isAdmin.collectAsStateWithLifecycle()
    val isAdminMode by sessionViewModel.isAdminMode.collectAsStateWithLifecycle()

    val onSignOut: () -> Unit = {
        AuthManager.signOut(credentialManager = credentialManager, scope = scope)
    }

    if (isAdmin && isAdminMode) {
        AdminShell(
            uid = uid,
            sessionViewModel = sessionViewModel,
            isDarkTheme = isDarkTheme,
            onSelectDarkMode = onSelectDarkMode,
            onSignOut = onSignOut
        )
    } else {
        UserShell(
            sessionViewModel = sessionViewModel,
            eventsViewModel = eventsViewModel,
            isAdmin = isAdmin,
            isDarkTheme = isDarkTheme,
            onSelectDarkMode = onSelectDarkMode,
            onSignOut = onSignOut
        )
    }
}

@Composable
private fun UserShell(
    sessionViewModel: UserSessionViewModel,
    eventsViewModel: UserEventsViewModel,
    isAdmin: Boolean,
    isDarkTheme: Boolean,
    onSelectDarkMode: (Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by sessionViewModel.userProfile.collectAsStateWithLifecycle()
    val notificationsState by sessionViewModel.notifications.collectAsStateWithLifecycle()
    val unreadCount by sessionViewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val isSavingProfile by sessionViewModel.isSavingProfile.collectAsStateWithLifecycle()
    val sessionMessage by sessionViewModel.actionMessage.collectAsStateWithLifecycle()

    val publishedEventsState by eventsViewModel.publishedEvents.collectAsStateWithLifecycle()
    val filteredEventsState by eventsViewModel.filteredEvents.collectAsStateWithLifecycle()
    val bookingsState by eventsViewModel.userBookings.collectAsStateWithLifecycle()
    val favoriteIds by eventsViewModel.favoriteIds.collectAsStateWithLifecycle()
    val searchQuery by eventsViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by eventsViewModel.selectedCategory.collectAsStateWithLifecycle()
    val dateFilter by eventsViewModel.dateFilter.collectAsStateWithLifecycle()
    val locationFilter by eventsViewModel.locationFilter.collectAsStateWithLifecycle()
    val sortOption by eventsViewModel.sortOption.collectAsStateWithLifecycle()
    val isSubmitting by eventsViewModel.isSubmitting.collectAsStateWithLifecycle()
    val eventsMessage by eventsViewModel.actionMessage.collectAsStateWithLifecycle()

    LaunchedEffect(sessionMessage) {
        sessionMessage?.let {
            snackbarHostState.showSnackbar(it)
            sessionViewModel.clearMessage()
        }
    }
    LaunchedEffect(eventsMessage) {
        eventsMessage?.let {
            snackbarHostState.showSnackbar(it)
            eventsViewModel.clearMessage()
        }
    }

    val navItems = remember {
        listOf(
            NavDestinationItem(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            NavDestinationItem(Routes.EXPLORE, "Explore", Icons.Filled.Explore, Icons.Outlined.Explore, "nav_explore"),
            NavDestinationItem(Routes.BOOKINGS, "Bookings", Icons.Filled.ConfirmationNumber, Icons.Outlined.ConfirmationNumber, "nav_bookings"),
            NavDestinationItem(Routes.FAVORITES, "Favorites", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder, "nav_favorites"),
            NavDestinationItem(Routes.PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
        )
    }

    val showChrome = currentRoute in navItems.map { it.route }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (showChrome && useRail) {
                    NavigationRail(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME
                    ) {
                        composable(Routes.HOME) {
                            val userProfile = (profileState as? UiState.Success)?.data
                            HomeScreen(
                                userProfile = userProfile,
                                eventsState = publishedEventsState,
                                favoriteIds = favoriteIds,
                                unreadNotificationsCount = unreadCount,
                                isAdmin = isAdmin,
                                onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                                onOpenProfile = { navigateTopLevel(Routes.PROFILE) },
                                onOpenExplore = { q, cat ->
                                    eventsViewModel.setSearchQuery(q)
                                    eventsViewModel.setSelectedCategory(cat)
                                    navigateTopLevel(Routes.EXPLORE)
                                },
                                onOpenEventDetails = { id -> navController.navigate(Routes.eventDetail(id)) },
                                onToggleFavorite = { id -> eventsViewModel.toggleFavorite(id) },
                                onSwitchToAdminMode = { sessionViewModel.setAdminMode(true) }
                            )
                        }

                        composable(Routes.EXPLORE) {
                            ExploreScreen(
                                eventsState = filteredEventsState,
                                searchQuery = searchQuery,
                                selectedCategory = selectedCategory,
                                dateFilter = dateFilter,
                                locationFilter = locationFilter,
                                sortOption = sortOption,
                                favoriteIds = favoriteIds,
                                onSearchQueryChange = eventsViewModel::setSearchQuery,
                                onCategorySelected = eventsViewModel::setSelectedCategory,
                                onDateFilterSelected = eventsViewModel::setDateFilter,
                                onLocationFilterChange = eventsViewModel::setLocationFilter,
                                onSortOptionSelected = eventsViewModel::setSortOption,
                                onClearFilters = eventsViewModel::clearFilters,
                                onOpenEventDetails = { id -> navController.navigate(Routes.eventDetail(id)) },
                                onToggleFavorite = eventsViewModel::toggleFavorite
                            )
                        }

                        composable(Routes.BOOKINGS) {
                            MyBookingsScreen(
                                bookingsState = bookingsState,
                                isSubmitting = isSubmitting,
                                onExploreEvents = { navigateTopLevel(Routes.EXPLORE) },
                                onOpenEventDetails = { id -> navController.navigate(Routes.eventDetail(id)) },
                                onCancelBooking = { booking, onDone ->
                                    eventsViewModel.cancelBooking(booking, onDone)
                                }
                            )
                        }

                        composable(Routes.FAVORITES) {
                            FavoritesScreen(
                                eventsState = publishedEventsState,
                                favoriteIds = favoriteIds,
                                onExploreEvents = { navigateTopLevel(Routes.EXPLORE) },
                                onOpenEventDetails = { id -> navController.navigate(Routes.eventDetail(id)) },
                                onToggleFavorite = eventsViewModel::toggleFavorite
                            )
                        }

                        composable(Routes.PROFILE) {
                            ProfileScreen(
                                profileState = profileState,
                                isAdmin = isAdmin,
                                isAdminMode = false,
                                isDarkMode = isDarkTheme,
                                isSaving = isSavingProfile,
                                onToggleAdminMode = { sessionViewModel.setAdminMode(it) },
                                onSelectDarkMode = onSelectDarkMode,
                                onUpdateProfile = { name, phone, img, done ->
                                    sessionViewModel.updateProfile(name, phone, img, done)
                                },
                                onSendPasswordReset = { email ->
                                    sessionViewModel.sendPasswordResetEmail(email)
                                },
                                onOpenBookings = { navigateTopLevel(Routes.BOOKINGS) },
                                onOpenFavorites = { navigateTopLevel(Routes.FAVORITES) },
                                onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                                onSignOut = onSignOut
                            )
                        }

                        composable(Routes.NOTIFICATIONS) {
                            NotificationsScreen(
                                notificationsState = notificationsState,
                                onBack = { navController.popBackStack() },
                                onMarkRead = sessionViewModel::markNotificationRead,
                                onMarkAllRead = sessionViewModel::markAllNotificationsRead,
                                onOpenEventDetails = { eventId -> navController.navigate(Routes.eventDetail(eventId)) }
                            )
                        }

                        composable(
                            route = Routes.EVENT_DETAIL,
                            arguments = listOf(navArgument("eventId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val eventId = backStackEntry.arguments?.getString("eventId").orEmpty()
                            val cachedEvent = (publishedEventsState as? UiState.Success)?.data
                                ?.firstOrNull { it.eventId == eventId }
                            val eventFlow = remember(eventId) { eventsViewModel.observeEventById(eventId) }
                            val observedEventState by eventFlow.collectAsStateWithLifecycle(
                                initialValue = if (cachedEvent != null) UiState.Success(cachedEvent) else UiState.Loading
                            )
                            val eventState = if (cachedEvent != null && observedEventState is UiState.Loading) {
                                UiState.Success(cachedEvent)
                            } else {
                                observedEventState
                            }
                            val activeEvent = (eventState as? UiState.Success)?.data
                            val userProfile = (profileState as? UiState.Success)?.data
                            val activeBookingsForEvent = remember(bookingsState, eventId) {
                                (bookingsState as? UiState.Success)?.data
                                    ?.filter { it.eventId == eventId && it.statusEnum != BookingStatus.Cancelled }
                                    ?: emptyList()
                            }

                            EventDetailScreen(
                                eventState = eventState,
                                userProfile = userProfile,
                                activeBookingsForEvent = activeBookingsForEvent,
                                isFavorite = favoriteIds.contains(eventId),
                                isSubmitting = isSubmitting,
                                onBack = { navController.popBackStack() },
                                onViewBookings = { navigateTopLevel(Routes.BOOKINGS) },
                                onToggleFavorite = { eventsViewModel.toggleFavorite(eventId) },
                                onRegister = { count, phone, notes, done ->
                                    if (activeEvent != null && userProfile != null) {
                                        eventsViewModel.registerForEvent(
                                            user = userProfile,
                                            event = activeEvent,
                                            attendeeCount = count,
                                            phone = phone,
                                            notes = notes,
                                            onSuccess = done
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminShell(
    uid: String,
    sessionViewModel: UserSessionViewModel,
    isDarkTheme: Boolean,
    onSelectDarkMode: (Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    val adminViewModel: AdminViewModel = viewModel(
        key = "admin_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AdminViewModel(
                    eventRepository = EventRepository(db),
                    bookingRepository = BookingRepository(db),
                    userRepository = UserRepository(db),
                    notificationRepository = NotificationRepository(db),
                    currentUserId = uid
                )
            }
        }
    )

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }

    val eventsState by adminViewModel.allEvents.collectAsStateWithLifecycle()
    val bookingsState by adminViewModel.allBookings.collectAsStateWithLifecycle()
    val usersState by adminViewModel.allUsers.collectAsStateWithLifecycle()
    val isBusy by adminViewModel.isBusy.collectAsStateWithLifecycle()
    val adminMessage by adminViewModel.actionMessage.collectAsStateWithLifecycle()

    val profileState by sessionViewModel.userProfile.collectAsStateWithLifecycle()
    val isSavingProfile by sessionViewModel.isSavingProfile.collectAsStateWithLifecycle()
    val sessionMessage by sessionViewModel.actionMessage.collectAsStateWithLifecycle()

    LaunchedEffect(adminMessage) {
        adminMessage?.let {
            snackbarHostState.showSnackbar(it)
            adminViewModel.clearMessage()
        }
    }
    LaunchedEffect(sessionMessage) {
        sessionMessage?.let {
            snackbarHostState.showSnackbar(it)
            sessionViewModel.clearMessage()
        }
    }

    val navItems = remember {
        listOf(
            NavDestinationItem(Routes.ADMIN_DASHBOARD, "Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_admin_dashboard"),
            NavDestinationItem(Routes.ADMIN_EVENTS, "Events", Icons.Filled.Event, Icons.Outlined.Event, "nav_admin_events"),
            NavDestinationItem(Routes.ADMIN_BOOKINGS, "Bookings", Icons.Filled.ConfirmationNumber, Icons.Outlined.ConfirmationNumber, "nav_admin_bookings"),
            NavDestinationItem(Routes.ADMIN_USERS, "Users", Icons.Filled.Group, Icons.Outlined.Group, "nav_admin_users"),
            NavDestinationItem(Routes.ADMIN_PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_admin_profile")
        )
    }

    val showChrome = currentRoute in navItems.map { it.route }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (showChrome && useRail) {
                    NavigationRail(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.ADMIN_DASHBOARD
                    ) {
                        composable(Routes.ADMIN_DASHBOARD) {
                            AdminDashboardScreen(
                                eventsState = eventsState,
                                bookingsState = bookingsState,
                                usersState = usersState,
                                onCreateEvent = { navController.navigate(Routes.adminEventForm(null)) },
                                onOpenNotifications = { navController.navigate(Routes.ADMIN_NOTIFICATIONS) },
                                onSwitchToUserMode = { sessionViewModel.setAdminMode(false) }
                            )
                        }

                        composable(Routes.ADMIN_EVENTS) {
                            AdminManageEventsScreen(
                                eventsState = eventsState,
                                bookingsState = bookingsState,
                                isBusy = isBusy,
                                onAddEvent = { navController.navigate(Routes.adminEventForm(null)) },
                                onEditEvent = { id -> navController.navigate(Routes.adminEventForm(id)) },
                                onUpdateEventStatus = adminViewModel::updateEventStatus,
                                onDeleteEvent = adminViewModel::deleteEvent
                            )
                        }

                        composable(Routes.ADMIN_BOOKINGS) {
                            AdminBookingsScreen(
                                bookingsState = bookingsState,
                                isBusy = isBusy,
                                onUpdateBookingStatus = adminViewModel::updateBookingStatus
                            )
                        }

                        composable(Routes.ADMIN_USERS) {
                            AdminUsersScreen(
                                usersState = usersState,
                                bookingsState = bookingsState,
                                currentAdminId = uid,
                                isBusy = isBusy,
                                onUpdateUserAccess = adminViewModel::updateUserAccess
                            )
                        }

                        composable(Routes.ADMIN_PROFILE) {
                            ProfileScreen(
                                profileState = profileState,
                                isAdmin = true,
                                isAdminMode = true,
                                isDarkMode = isDarkTheme,
                                isSaving = isSavingProfile,
                                onToggleAdminMode = { sessionViewModel.setAdminMode(it) },
                                onSelectDarkMode = onSelectDarkMode,
                                onUpdateProfile = { name, phone, img, done ->
                                    sessionViewModel.updateProfile(name, phone, img, done)
                                },
                                onSendPasswordReset = { email ->
                                    sessionViewModel.sendPasswordResetEmail(email)
                                },
                                onOpenBookings = {},
                                onOpenFavorites = {},
                                onOpenNotifications = { navController.navigate(Routes.ADMIN_NOTIFICATIONS) },
                                onSignOut = onSignOut
                            )
                        }

                        composable(
                            route = Routes.ADMIN_EVENT_FORM,
                            arguments = listOf(
                                navArgument("eventId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            )
                        ) { backStackEntry ->
                            val eventId = backStackEntry.arguments?.getString("eventId")
                            val existingEvent = if (!eventId.isNullOrBlank()) {
                                (eventsState as? UiState.Success)?.data?.firstOrNull { it.eventId == eventId }
                            } else {
                                null
                            }
                            AdminEventFormScreen(
                                existingEvent = existingEvent,
                                isBusy = isBusy,
                                onCancel = { navController.popBackStack() },
                                onSave = { event, isNew, notifyUsers ->
                                    adminViewModel.saveEvent(event, isNew, notifyUsers) {
                                        navController.popBackStack()
                                    }
                                }
                            )
                        }

                        composable(Routes.ADMIN_NOTIFICATIONS) {
                            AdminNotificationsScreen(
                                eventsState = eventsState,
                                isBusy = isBusy,
                                onBack = { navController.popBackStack() },
                                onSendNotification = adminViewModel::sendNotification
                            )
                        }
                    }
                }
            }
        }
    }
}
