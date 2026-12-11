package com.example.myapplication.ui

import android.util.Log
import com.example.myapplication.ui.components.DelayedLoading
import androidx.compose.runtime.DisposableEffect
import com.example.myapplication.clubs.ClubManager
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.material3.Scaffold
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.ui.events.club.ClubEventDetailsPageFirebase
import com.example.myapplication.ui.events.club.ClubEventsPageFirebase
import com.example.myapplication.ui.theme.White
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.myapplication.ui.club.student.ViewAllClubsPage
import com.example.myapplication.Role
import com.example.myapplication.ui.components.ComingSoon
import com.example.myapplication.ui.components.LoginRequired
import com.example.myapplication.ui.components.Offline
import com.example.myapplication.login.rememberIsOnline
import com.example.myapplication.ui.events.club.CreateEventPageFirebase
import com.example.myapplication.events.properties.Event
import com.example.myapplication.clubs.properties.Club
import androidx.compose.ui.platform.LocalContext
import com.example.myapplication.login.AuthManager
import com.example.myapplication.clubs.MembershipManager
import com.example.myapplication.notifications.AppNotificationManager
import com.example.myapplication.notifications.EventReminders
import com.example.myapplication.notifications.PhoneNotifications
import com.example.myapplication.notifications.ReminderRules
import com.example.myapplication.ui.components.MessagePopup
import com.example.myapplication.ui.notifications.NotificationsPageFirebase
import com.example.myapplication.ui.events.student.DiscoverPageFirebase
import com.example.myapplication.ui.club.student.ClubPageFirebase
import com.example.myapplication.ui.club.committee.ClubEditPage
import com.example.myapplication.ui.club.committee.ClubMembersPageFirebase
import com.example.myapplication.ui.club.committee.ClubStatisticsPageFirebase
import com.example.myapplication.ui.user.ViewAsSection
import com.example.myapplication.ui.events.student.EventDetailsPageFirebase
import com.example.myapplication.ui.user.Profile
import com.example.myapplication.ui.calendar.CalendarPage
import com.example.myapplication.ui.calendar.CalendarViewModel

//The logged-in app, bottom nav bar shared by every tab, and the page for the selected tab
@Composable
fun MainApp(
    role: Role,
    clubId: String? = null,
    startOnClubTab: Boolean = false,
    onSignOut: () -> Unit = {},
    onRoleChange: (Role, String?) -> Unit = { _, _ -> }
) {
    val online = rememberIsOnline()
    val context = LocalContext.current
    var popup by remember { mutableStateOf<String?>(null) }

    //Set reminders again for signed-up events, and show new event reminders as a pop-up while the app is open
    LaunchedEffect(Unit) {
        val user = AuthManager.currentUser
        if (user != null && !PhoneNotifications.needsPermission(context)) {
            EventReminders.scheduleAll(context, user.uid)
        }
    }
    DisposableEffect(Unit) {
        val user = AuthManager.currentUser
        var stopListening: () -> Unit = {}
        if (user != null) {
            stopListening = AppNotificationManager.listenForNew(user.uid) { notification ->
                if (!ReminderRules.isError(notification)) {
                    popup = notification
                }
            }
        }
        onDispose {
            stopListening()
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
            startOnClubTab = startOnClubTab,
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
    val calendarPage: @Composable () -> Unit = { CalendarTab() }
    val scanPage: @Composable () -> Unit = { AttendancePage() }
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
    startOnClubTab: Boolean,
    online: Boolean,
    popup: String?,
    onClosePopup: () -> Unit,
    onSignOut: () -> Unit,
    onRoleChange: (Role, String?) -> Unit
) {
    // After switching to Committee the user lands on the club's page
    var tab by rememberSaveable {
        mutableStateOf(if (startOnClubTab) CommitteeTab.Club else CommitteeTab.Events)
    }

    // Offline, Scan Attendance opens the attendance page. Back, or coming online, returns to the committee pages
    var scanningOffline by remember { mutableStateOf(false) }

    // An approved event has its own footer, and asks for this one to be hidden while the event is open
    var footerHidden by remember { mutableStateOf(false) }
    val setFooterHidden: (Boolean) -> Unit = { hidden -> footerHidden = hidden }

    CompositionLocalProvider(LocalHideCommitteeFooter provides setFooterHidden) {
        Scaffold(
            bottomBar = {
                if (!footerHidden) {
                    CommitteeNavigationBar(selected = tab, onSelect = { picked -> tab = picked })
                }
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                if (!online && scanningOffline) {
                    BackHandler { scanningOffline = false }
                    AttendancePage()
                } else if (!online) {
                    Offline(onScanAttendance = { scanningOffline = true })
                } else if (tab == CommitteeTab.Events) {
                    CommitteeEventsTab(clubId = clubId)
                } else if (tab == CommitteeTab.Calendar) {
                    CommitteeCalendarTab(clubId = clubId)
                } else if (tab == CommitteeTab.Members) {
                    ClubMembersPageFirebase(clubId = clubId)
                } else if (tab == CommitteeTab.Statistics) {
                    ClubStatisticsPageFirebase(clubId = clubId)
                } else if (tab == CommitteeTab.Club) {
                    CommitteeClubTab(role = role, clubId = clubId, onRoleChange = onRoleChange)
                }

                if (popup != null) {
                    MessagePopup(message = popup, isError = false, onClose = onClosePopup)
                }
            }
        }
    }
}

/**
 * Club tab is the club's own page, the same as the page students see, with Edit for the club's president and
 * the View As switch at the end. Edit opens the edit page on top, and an event opens its committee page.
 *
 * @param role Role in the club.
 * @param clubId Club the committee member is acting for.
 * @param onRoleChange Called with the new role and club.
 */
@Composable
private fun CommitteeClubTab(role: Role, clubId: String?, onRoleChange: (Role, String?) -> Unit) {
    var editingClub by remember { mutableStateOf<Club?>(null) }
    var openedEvent by remember { mutableStateOf<Event?>(null) }
    // Only the club's president (isPresident on their committee membership) can edit the club's details
    var isPresident by remember { mutableStateOf(false) }
    // True while View As asks the server to switch role or club, which shows the loading screen
    var switching by remember { mutableStateOf(false) }

    LaunchedEffect(clubId) {
        Log.d("SwitchClub", "5. Club tab is showing " + clubId)
        isPresident = false
        val uid = AuthManager.currentUserId()
        if (uid != null && clubId != null) {
            try {
                isPresident = MembershipManager.isPresidentOf(uid, clubId)
            } catch (e: Exception) {
                print("Error: $e")
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (clubId == null) {
            ComingSoon("Club")
        } else {
            key(clubId) {
                ClubPageFirebase(
                    clubId = clubId,
                    showBack = false,
                    canEdit = true,
                    showEdit = isPresident,
                    onEdit = { club -> editingClub = club },
                    onEventClick = { event, _ -> openedEvent = event },
                    footer = {
                        ViewAsSection(
                            role = role,
                            clubId = clubId,
                            onRoleChange = onRoleChange,
                            onSwitchingChange = { isSwitching -> switching = isSwitching }
                        )
                    }
                )
            }
        }

        //The club page keeps listening to its club, so it shows the saved details after going back
        val club = editingClub
        if (club != null) {
            ClubEditPage(
                club = club,
                onBack = { editingClub = null },
                onSaved = { editingClub = null }
            )
        }

        val opened = openedEvent
        if (opened != null) {
            BackHandler { openedEvent = null }
            Box(Modifier.fillMaxSize().background(White)) {
                key(opened.id) {
                    ClubEventDetailsPageFirebase(
                        event = opened,
                        clubId = clubId,
                        onBack = { openedEvent = null },
                        onCancelled = { openedEvent = null }
                    )
                }
            }
        }

        // The loading screen while switching, the same as every other page that is loading
        DelayedLoading(isLoading = switching)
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
                AttendancePage()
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

/**
 * The page for scanning attendance, the same for students, committee and logged out users. It works offline.
 */
@Composable
private fun AttendancePage() {
    ComingSoon("Scan Attendance")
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
    var clubs by remember { mutableStateOf<List<Club>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var pages by remember { mutableStateOf<List<OpenPage>>(emptyList()) }
    var joinedClubIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var memberCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    //Listen to every club while the Clubs tab is open, so a new or changed club shows straight away
    DisposableEffect(Unit) {
        val stopListening = ClubManager.listenToClubs { loadedClubs, error ->
            isLoading = false
            if (error == null) {
                clubs = loadedClubs
            }
        }
        onDispose { stopListening() }
    }

    //Joined clubs and member counts, for the clubs filter, loaded again when back on the list
    LaunchedEffect(pages.isEmpty()) {
        if (pages.isEmpty()) {
            val user = AuthManager.currentUser
            if (user != null) {
                launch {
                    try {
                        joinedClubIds = MembershipManager.getJoinedClubIds(user.uid)
                    } catch (e: Exception) {
                        print("Error: $e")
                    }
                }
            }
            launch {
                try {
                    memberCounts = MembershipManager.getMemberCounts()
                } catch (e: Exception) {
                    print("Error: $e")
                }
            }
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

/**
 * Shows the committee calendar tab with the club's approved events.
 *
 * @param clubId Club the committee member is acting for, or null if no club is selected.
 */
@Composable
private fun CommitteeCalendarTab(clubId: String?) {
    //One view model for each club, so switching club does not show the old club's events
    val vm: CalendarViewModel = viewModel(key = "calendar_club_$clubId")
    val events by vm.events.collectAsState()
    val posters by vm.posters.collectAsState()

    LaunchedEffect(clubId) { vm.loadClub(clubId) }

    CalendarPage(
        events = events,
        posters = posters,
        onEventSelected = { event -> vm.loadPoster(event.id) }
    )
}

/**
 * Shows the student calendar tab with the events the student signed up for.
 */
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
