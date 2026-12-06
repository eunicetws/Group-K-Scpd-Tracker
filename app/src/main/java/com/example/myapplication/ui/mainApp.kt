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
import com.example.myapplication.memberships.MembershipManager
import com.example.myapplication.notifications.AppNotificationManager
import com.example.myapplication.notifications.EventReminders
import com.example.myapplication.notifications.PhoneNotifications
import com.example.myapplication.notifications.ReminderRules
import com.example.myapplication.ui.components.MessagePopup
import com.example.myapplication.ui.notifications.NotificationsPageFirebase
import com.google.firebase.firestore.ListenerRegistration
import com.example.myapplication.ui.events.DiscoverPageFirebase
import com.example.myapplication.ui.clubs.ClubPageFirebase
import com.example.myapplication.ui.events.EventDetailsPageFirebase
import com.example.myapplication.ui.events.SeeAllEventsPage
import com.example.myapplication.ui.events.SeeAllSection
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.PosterUpload
import com.example.myapplication.ui.user.Profile
import com.example.myapplication.ui.calendar.CalendarPage
import com.example.myapplication.ui.calendar.CalendarViewModel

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
    val calendarPage: @Composable () -> Unit = { CalendarTab() }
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

//A page opened on top of a tab: an event's details or a club's page
private sealed class OpenPage {
    data class EventPage(val event: Event, val club: Club?) : OpenPage()
    data class ClubPage(val clubId: String) : OpenPage()
}

/**
 * Params: pages (opened pages, the last one on top), onOpen, onClose (closes the top page)
 *
 * Shows the opened pages on top of each other, so back always returns to the page before.
 * Event Details can open its club, and a club page can open its events.
 */
@Composable
private fun OpenPages(pages: List<OpenPage>, onOpen: (OpenPage) -> Unit, onClose: () -> Unit) {
    for (page in pages) {
        key(page) {
            if (page is OpenPage.EventPage) {
                EventDetailsPageFirebase(
                    event = page.event,
                    club = page.club,
                    onBack = onClose,
                    onClubClick = { club -> onOpen(OpenPage.ClubPage(club.id)) }
                )
            } else if (page is OpenPage.ClubPage) {
                ClubPageFirebase(
                    clubId = page.clubId,
                    onBack = onClose,
                    onEventClick = { event, club -> onOpen(OpenPage.EventPage(event, club)) }
                )
            }
        }
    }
}

/**
 * Params: pages, page
 *
 * Returns the pages with a new page on top.
 */
private fun withPage(pages: List<OpenPage>, page: OpenPage): List<OpenPage> {
    val updated = pages.toMutableList()
    updated.add(page)
    return updated
}

/**
 * Params: pages
 *
 * Returns the pages without the top one.
 */
private fun withoutTop(pages: List<OpenPage>): List<OpenPage> {
    if (pages.isEmpty()) {
        return pages
    }
    return pages.subList(0, pages.size - 1).toList()
}

//Discover tab shows Discover, with events, clubs and notifications opened on top
@Composable
private fun DiscoverTab() {
    var pages by remember { mutableStateOf<List<OpenPage>>(emptyList()) }
    var showNotifications by remember { mutableStateOf(false) }

    //Discover stays underneath, so going back returns to the same row or See all page
    Box(Modifier.fillMaxSize()) {
        DiscoverPageFirebase(
            onEventClick = { picked, club -> pages = withPage(pages, OpenPage.EventPage(picked, club)) },
            onBellClick = { showNotifications = true }
        )

        //The bell opens the Notification page
        if (showNotifications) {
            NotificationsPageFirebase(onBack = { showNotifications = false })
        }

        OpenPages(pages, onOpen = { page -> pages = withPage(pages, page) }, onClose = { pages = withoutTop(pages) })
    }
}

//Profile tab shows Profile, with events and clubs opened on top
@Composable
private fun ProfileTab(
    role: Role,
    clubId: String?,
    onRoleChange: (Role, String?) -> Unit,
    onSignOut: () -> Unit
) {
    var pages by remember { mutableStateOf<List<OpenPage>>(emptyList()) }

    //Profile stays underneath, so going back returns to the same place
    Box(Modifier.fillMaxSize()) {
        Profile(
            role = role,
            clubId = clubId,
            onRoleChange = onRoleChange,
            onSignOut = onSignOut,
            onEventClick = { picked, club -> pages = withPage(pages, OpenPage.EventPage(picked, club)) }
        )
        OpenPages(pages, onOpen = { page -> pages = withPage(pages, page) }, onClose = { pages = withoutTop(pages) })
    }
}

//Clubs tab shows the list, with clubs and events opened on top
@Composable
private fun ClubsTab() {
    val vm: ClubsViewModel = viewModel()
    val clubs by vm.clubs.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    var pages by remember { mutableStateOf<List<OpenPage>>(emptyList()) }
    var joinedClubIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var memberCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    //Joined clubs and member counts, for the clubs filter, loaded again when back on the list
    LaunchedEffect(pages.isEmpty()) {
        if (pages.isEmpty()) {
            val user = AuthManager.currentUser
            if (user != null) {
                MembershipManager.getJoinedClubIds(user.uid) { joined -> joinedClubIds = joined }
            }
            MembershipManager.getMemberCounts { counts -> memberCounts = counts }
        }
    }

    //The list stays underneath, so going back returns to the same place
    Box(Modifier.fillMaxSize()) {
        ViewAllClubsPage(
            clubs = clubs,
            isLoading = isLoading,
            joinedClubIds = joinedClubIds,
            memberCounts = memberCounts,
            onClubClick = { club -> pages = withPage(pages, OpenPage.ClubPage(club.id)) }
        )
        OpenPages(pages, onOpen = { page -> pages = withPage(pages, page) }, onClose = { pages = withoutTop(pages) })
    }
}

//calendar tab
@Composable
private fun CalendarTab() {
    val vm: CalendarViewModel = viewModel()
    val events by vm.events.collectAsState()
    val posters by vm.posters.collectAsState()

    LaunchedEffect(Unit) { vm.load() }

    CalendarPage(
        events = events,
        posters = posters,
        onEventSelected = { event -> vm.loadPoster(event.id) }
    )
}
