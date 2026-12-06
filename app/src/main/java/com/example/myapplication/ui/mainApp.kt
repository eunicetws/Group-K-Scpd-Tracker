package com.example.myapplication.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.material3.Scaffold
import com.example.myapplication.events.EventStatus
import com.example.myapplication.ui.events.ClubEventDetailsPageFirebase
import com.example.myapplication.ui.events.ClubEventsPageFirebase
import com.example.myapplication.ui.theme.White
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

    //Each role has its own footer and pages
    if (role == Role.STUDENT) {
        StudentApp(
            role = role,
            clubId = clubId,
            online = online,
            popup = popup,
            onClosePopup = { popup = null },
            onSignOut = onSignOut,
            onRoleChange = onRoleChange
        )
    } else if (role == Role.COMMITTEE) {
        CommitteeApp(
            role = role,
            clubId = clubId,
            online = online,
            popup = popup,
            onClosePopup = { popup = null },
            onSignOut = onSignOut,
            onRoleChange = onRoleChange
        )
    }
}

//The student app, its own footer (discover, calendar, scan, clubs, profile) and the page for the selected tab
@Composable
private fun StudentApp(
    role: Role,
    clubId: String?,
    online: Boolean,
    popup: String?,
    onClosePopup: () -> Unit,
    onSignOut: () -> Unit,
    onRoleChange: (Role, String?) -> Unit
) {
    var tab by rememberSaveable { mutableStateOf(AppTab.Discover) }

    val discoverPage: @Composable () -> Unit = { DiscoverTab() }
    val calendarPage: @Composable () -> Unit = { ComingSoon("Calendar") }
    val scanPage: @Composable () -> Unit = { ComingSoon("Check In") }
    val clubsPage: @Composable () -> Unit = { ClubsTab() }
    val profilePage: @Composable () -> Unit = { ProfileTab(role = role, clubId = clubId, onRoleChange = onRoleChange, onSignOut = onSignOut) }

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

            if (popup != null) {
                MessagePopup(message = popup, isError = false, onClose = onClosePopup)
            }
        }
    }
}

//The committee app, its own footer (events, calendar, committee and members, statistics, club) and the page for the selected tab
@Composable
private fun CommitteeApp(
    role: Role,
    clubId: String?,
    online: Boolean,
    popup: String?,
    onClosePopup: () -> Unit,
    onSignOut: () -> Unit,
    onRoleChange: (Role, String?) -> Unit
) {
    var tab by rememberSaveable { mutableStateOf(CommitteeTab.Events) }

    Scaffold(
        bottomBar = { CommitteeNavigationBar(selected = tab, onSelect = { picked -> tab = picked }) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (!online) {
                Offline()
            } else if (tab == CommitteeTab.Events) {
                CommitteeEventsTab(clubId = clubId)
            } else if (tab == CommitteeTab.Calendar) {
                ComingSoon("Calendar")
            } else if (tab == CommitteeTab.Members) {
                ComingSoon("Committee & Members")
            } else if (tab == CommitteeTab.Statistics) {
                ComingSoon("Statistics")
            } else if (tab == CommitteeTab.Club) {
                //Club Details is not built yet, so Profile (sign out and switch role) is here for now
                ProfileTab(role = role, clubId = clubId, onRoleChange = onRoleChange, onSignOut = onSignOut)
            }

            if (popup != null) {
                MessagePopup(message = popup, isError = false, onClose = onClosePopup)
            }
        }
    }
}

//Events tab shows the club's events, the bell's notifications, the create event page or one event's details
@Composable
private fun CommitteeEventsTab(clubId: String?) {
    var openedEvent by remember { mutableStateOf<Event?>(null) }
    var showNotifications by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableStateOf(0) }
    var submittedMessage by remember { mutableStateOf<String?>(null) }

    //The events page stays underneath, so going back returns to the same place
    Box(Modifier.fillMaxSize()) {
        ClubEventsPageFirebase(
            clubId = clubId,
            refreshKey = refreshKey,
            onBellClick = { showNotifications = true },
            onEventClick = { picked -> openedEvent = picked },
            onCreateClick = { creating = true }
        )

        if (showNotifications) {
            NotificationsPageFirebase(onBack = { showNotifications = false })
        }

        //Load the events again after leaving the create page, so a new event shows up
        if (creating) {
            BackHandler {
                creating = false
                refreshKey += 1
            }
            Box(Modifier.fillMaxSize().background(White)) {
                key(clubId) {
                    CreateEventPageFirebase(
                        clubId = clubId,
                        onBack = {
                            creating = false
                            refreshKey = refreshKey + 1
                        },
                        //A submitted event is PENDING, so it shows in Pending Approval
                        onSubmitted = {
                            creating = false
                            refreshKey = refreshKey + 1
                            submittedMessage = "Event submitted for approval. It is now under Pending Approval."
                        },
                        //A saved draft shows in Drafts
                        onDraftSaved = {
                            creating = false
                            refreshKey = refreshKey + 1
                            submittedMessage = "Draft saved. It is now under Drafts."
                        }
                    )
                }
            }
        }

        //One of the club's events, to edit while it is a draft or pending, otherwise to read
        val opened = openedEvent
        if (opened != null) {
            BackHandler { openedEvent = null }
            Box(Modifier.fillMaxSize().background(White)) {
                key(opened.id) {
                    ClubEventDetailsPageFirebase(
                        event = opened,
                        clubId = clubId,
                        onBack = { openedEvent = null },
                        onSubmitted = {
                            openedEvent = null
                            refreshKey = refreshKey + 1
                            if (opened.status == EventStatus.DRAFT) {
                                submittedMessage = "Event submitted for approval. It is now under Pending Approval."
                            } else {
                                submittedMessage = "Event resubmitted for approval. It is now under Pending Approval."
                            }
                        },
                        onResubmitted = {
                            openedEvent = null
                            refreshKey = refreshKey + 1
                            submittedMessage = "Event resubmitted for approval. It is now under Pending Approval."
                        },
                        onDraftSaved = {
                            openedEvent = null
                            refreshKey = refreshKey + 1
                            submittedMessage = "Draft saved. It is now under Drafts."
                        },
                        onCancelled = {
                            openedEvent = null
                            refreshKey = refreshKey + 1
                            submittedMessage = "Event cancelled."
                        },
                        onDeleted = {
                            openedEvent = null
                            refreshKey = refreshKey + 1
                            submittedMessage = "Draft deleted."
                        }
                    )
                }
            }
        }

        val shownMessage = submittedMessage
        if (shownMessage != null) {
            MessagePopup(message = shownMessage, isError = false, onClose = { submittedMessage = null })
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
