package com.example.myapplication.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.myapplication.ui.clubs.ClubDetailPage
import com.example.myapplication.ui.clubs.ClubsViewModel
import com.example.myapplication.ui.clubs.ViewAllClubsPage
import com.example.myapplication.Role
import com.example.myapplication.ui.components.ComingSoon
import com.example.myapplication.ui.components.LoginRequired
import com.example.myapplication.ui.components.Offline
import com.example.myapplication.login.rememberIsOnline
import com.example.myapplication.ui.events.CreateEventPageFirebase
import com.example.myapplication.events.Event
import com.example.myapplication.ui.clubs.Club
import androidx.compose.ui.platform.LocalContext
import com.example.myapplication.login.AuthManager
import com.example.myapplication.notifications.AppNotificationManager
import com.example.myapplication.notifications.EventReminders
import com.example.myapplication.notifications.PhoneNotifications
import com.example.myapplication.notifications.ReminderRules
import com.example.myapplication.ui.components.MessagePopup
import com.example.myapplication.ui.notifications.NotificationsPageFirebase
import com.google.firebase.firestore.ListenerRegistration
import com.example.myapplication.ui.events.DiscoverPageFirebase
import com.example.myapplication.ui.events.EventDetailsPageFirebase
import com.example.myapplication.ui.events.SeeAllEventsPage
import com.example.myapplication.ui.events.SeeAllSection
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.PosterUpload
import com.example.myapplication.ui.user.Profile

//The logged-in app, bottom nav bar shared by every tab, and the page for the selected tab
@Composable
fun MainApp(
    role: Role,
    clubId: String? = null,
    onSignOut: () -> Unit = {},
    onRoleChange: (Role, String?) -> Unit = { _, _ -> }
) {
    var tab by rememberSaveable { mutableStateOf(AppTab.Discover) }
    val online = rememberIsOnline()
    val context = LocalContext.current
    var popup by remember { mutableStateOf<String?>(null) }

    //Set reminders again for signed-up events, and show new event reminders as a pop-up while the app is open
    DisposableEffect(Unit) {
        val user = AuthManager.currentUser
        var listener: ListenerRegistration? = null
        if (user != null) {
            if (!PhoneNotifications.needsPermission(context)) {
                EventReminders.scheduleAll(context, user.uid)
            }
            listener = AppNotificationManager.listenForNew(user.uid) { notification ->
                if (!ReminderRules.isError(notification)) {
                    popup = notification
                }
            }
        }
        onDispose {
            listener?.remove()
        }
    }

    var discoverPage: @Composable () -> Unit = { ComingSoon("Discover") }
    val calendarPage: @Composable () -> Unit = { ComingSoon("Calendar") }
    var scanPage: @Composable () -> Unit = { ComingSoon("Scan QR") }
    var clubsPage: @Composable () -> Unit = { ClubsTab() }
    val profilePage: @Composable () -> Unit = { ProfileTab(role = role, clubId = clubId, onRoleChange = onRoleChange, onSignOut = onSignOut) }

    if (role == Role.STUDENT) {
        discoverPage = { DiscoverTab() }
        scanPage = { ComingSoon("Check In") }
    } else if (role == Role.COMMITTEE) {
        discoverPage = { ComingSoon("My Club Events") }
        scanPage = { ComingSoon("Attendance") }
        clubsPage = { key(clubId) { CreateEventPageFirebase(clubId = clubId) } }
    }

    Scaffold(
        bottomBar = { NavigationBar(selected = tab, onSelect = { picked -> tab = picked }) },
        //Header already handles the status bar, so don't add top padding here
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (!online && tab != AppTab.Scan) {
                Offline(onScanAttendance = { tab = AppTab.Scan })
            } else if (tab == AppTab.Discover) {
                discoverPage()
            } else if (tab == AppTab.Calendar) {
                calendarPage()
            } else if (tab == AppTab.Scan) {
                scanPage()
            } else if (tab == AppTab.Clubs) {
                clubsPage()
            } else if (tab == AppTab.Profile) {
                profilePage()
            }

            val shownPopup = popup
            if (shownPopup != null) {
                MessagePopup(message = shownPopup, isError = false, onClose = { popup = null })
            }
        }
    }
}

@Composable
fun LoggedOutApp(onGoToLogin: () -> Unit = {}) {
    var tab by rememberSaveable { mutableStateOf(AppTab.Discover) }
    val online = rememberIsOnline()

    Scaffold(
        bottomBar = { NavigationBar(selected = tab, onSelect = { picked -> tab = picked }) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (tab == AppTab.Scan) {
                ComingSoon("Scan Attendance")
            } else if (!online) {
                Offline(onScanAttendance = { tab = AppTab.Scan })
            } else {
                LoginRequired(
                    onGoToLogin = onGoToLogin,
                    onScanAttendance = { tab = AppTab.Scan }
                )
            }
        }
    }
}

//Discover tab shows Discover, or one event's details page after tapping its poster
@Composable
private fun DiscoverTab() {
    var openedEvent by remember { mutableStateOf<Event?>(null) }
    var openedClub by remember { mutableStateOf<Club?>(null) }
    var showNotifications by remember { mutableStateOf(false) }

    //Discover stays underneath, so going back returns to the same row or See all page
    Box(Modifier.fillMaxSize()) {
        DiscoverPageFirebase(
            onEventClick = { picked, club ->
                openedClub = club
                openedEvent = picked
            },
            onBellClick = { showNotifications = true }
        )

        //The bell opens the Notification page
        if (showNotifications) {
            NotificationsPageFirebase(onBack = { showNotifications = false })
        }

        val opened = openedEvent
        if (opened != null) {
            EventDetailsPageFirebase(
                event = opened,
                club = openedClub,
                onBack = { openedEvent = null }
            )
        }
    }
}

//Profile tab shows Profile, or one event's details page after tapping its poster
@Composable
private fun ProfileTab(
    role: Role,
    clubId: String?,
    onRoleChange: (Role, String?) -> Unit,
    onSignOut: () -> Unit
) {
    var openedEvent by remember { mutableStateOf<Event?>(null) }
    var openedClub by remember { mutableStateOf<Club?>(null) }

    //Profile stays underneath, so going back returns to the same place
    Box(Modifier.fillMaxSize()) {
        Profile(
            role = role,
            clubId = clubId,
            onRoleChange = onRoleChange,
            onSignOut = onSignOut,
            onEventClick = { picked, club ->
                openedClub = club
                openedEvent = picked
            }
        )
        val opened = openedEvent
        if (opened != null) {
            EventDetailsPageFirebase(
                event = opened,
                club = openedClub,
                onBack = { openedEvent = null }
            )
        }
    }
}

//clubs tab shows the list, or one club's details, after tapping it
@Composable
private fun ClubsTab() {
    val vm: ClubsViewModel = viewModel()
    val clubs by vm.clubs.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    val selectedClub by vm.selectedClub.collectAsState()
    val events by vm.events.collectAsState()
    var selectedId by remember { mutableStateOf<String?>(null) }
    var posters by remember { mutableStateOf<Map<String, PosterUpload>>(emptyMap()) }
    var seeAll by remember { mutableStateOf<SeeAllSection?>(null) }
    var openedEvent by remember { mutableStateOf<Event?>(null) }

    //Load each event's first poster, the same as Discover
    LaunchedEffect(events) {
        for (event in events) {
            if (!posters.containsKey(event.id)) {
                EventManager.getFirstPoster(event.id) { poster ->
                    if (poster != null) {
                        val updated = posters.toMutableMap()
                        updated[event.id] = poster
                        posters = updated
                    }
                }
            }
        }
    }

    if (selectedId == null) {
        ViewAllClubsPage(
            clubs = clubs,
            isLoading = isLoading,
            onClubClick = { club ->
                selectedId = club.id
                vm.loadClub(club.id)
            }
        )
    } else {
        //The club page stays underneath, so going back returns to the same place
        Box(Modifier.fillMaxSize()) {
            BackHandler { selectedId = null }
            ClubDetailPage(
                club = selectedClub,
                events = events,
                onBack = { selectedId = null },
                posters = posters,
                onSeeAll = { picked -> seeAll = picked },
                onEventClick = { picked -> openedEvent = picked }
            )

            //See all for one of the club's rows
            val section = seeAll
            if (section != null) {
                BackHandler { seeAll = null }
                val clubMap = mutableMapOf<String, Club>()
                for (club in clubs) {
                    clubMap[club.id] = club
                }
                SeeAllEventsPage(
                    title = section.title,
                    events = section.events,
                    filter = section.filter,
                    clubs = clubMap,
                    posters = posters,
                    joinedClubIds = emptySet(),
                    startPickedClubs = section.startPickedClubs,
                    onEventClick = { picked -> openedEvent = picked }
                )
            }

            //Event details on top
            val opened = openedEvent
            if (opened != null) {
                EventDetailsPageFirebase(
                    event = opened,
                    club = selectedClub,
                    onBack = { openedEvent = null }
                )
            }
        }
    }
}
