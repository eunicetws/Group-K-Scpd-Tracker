/*
 * The logged-in app and the logged-out app: the admin, student or committee app for each user, the bottom bar, the
 * page of each tab, and the pages opened on top of a tab. Used by MainActivity once the login has been checked.
 */
package com.example.myapplication.ui

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.myapplication.Role
import com.example.myapplication.clubs.ClubManager
import com.example.myapplication.clubs.MembershipManager
import com.example.myapplication.clubs.properties.Club
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.login.authentication.AuthManager
import com.example.myapplication.login.rememberIsOnline
import com.example.myapplication.notifications.AppNotificationManager
import com.example.myapplication.notifications.EventReminders
import com.example.myapplication.notifications.PhoneNotifications
import com.example.myapplication.notifications.properties.ReminderRules
import com.example.myapplication.offline.OfflineCache
import com.example.myapplication.ui.attendance.student.ScanPage
import com.example.myapplication.ui.attendance.student.SignedOutScans
import com.example.myapplication.ui.calendar.CalendarPage
import com.example.myapplication.ui.calendar.CalendarViewModel
import com.example.myapplication.ui.events.component.PillButton
import com.example.myapplication.ui.club.admin.AddClubPage
import com.example.myapplication.ui.club.admin.AdminClubStatus
import com.example.myapplication.clubs.AdminClubManager
import com.example.myapplication.clubs.properties.ClubRules
import androidx.compose.material3.FilterChip
import com.example.myapplication.ui.club.admin.AdminClubCommittee
import com.example.myapplication.ui.club.committee.ClubEditPage
import com.example.myapplication.ui.club.committee.ClubMembersPageFirebase
import com.example.myapplication.ui.club.committee.ClubStatisticsPageFirebase
import com.example.myapplication.ui.club.student.ClubPageFirebase
import com.example.myapplication.ui.club.student.ViewAllClubsPage
import com.example.myapplication.ui.components.ComingSoon
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.components.LoginRequired
import com.example.myapplication.ui.components.MessagePopup
import com.example.myapplication.ui.components.Offline
import com.example.myapplication.ui.components.hiddenWhen
import com.example.myapplication.ui.events.club.ClubEventDetailsPageFirebase
import com.example.myapplication.ui.events.club.ClubEventsPageFirebase
import com.example.myapplication.ui.events.club.CreateEventPageFirebase
import com.example.myapplication.ui.events.student.DiscoverPageFirebase
import com.example.myapplication.ui.events.student.EventDetailsPageFirebase
import com.example.myapplication.ui.notifications.NotificationsPageFirebase
import com.example.myapplication.ui.offline.OfflineClubEventsPage
import com.example.myapplication.ui.offline.OfflineClubPage
import com.example.myapplication.ui.offline.OfflineProfilePage
import com.example.myapplication.ui.theme.Pink
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.White
import com.example.myapplication.ui.user.Profile
import com.example.myapplication.ui.user.ViewAsSection
import com.example.myapplication.events.AdminEventManager
import com.example.myapplication.login.session.SecureSessionStore
import com.example.myapplication.ui.components.AppTab
import com.example.myapplication.ui.components.CommitteeNavigationBar
import com.example.myapplication.ui.components.CommitteeTab
import com.example.myapplication.ui.components.LocalHideCommitteeFooter
import com.example.myapplication.ui.components.NavigationBar
import com.example.myapplication.ui.events.admin.AdminApprovalViewModel
import com.example.myapplication.ui.components.AdminNavigationBar
import com.example.myapplication.ui.components.AdminTab
import com.example.myapplication.ui.components.Dropdown
import com.example.myapplication.ui.components.Header
import com.example.myapplication.ui.courses.admin.AddCourse
import com.example.myapplication.ui.courses.admin.AddSchool
import com.example.myapplication.ui.events.admin.AdminApprovalScreen
import com.example.myapplication.ui.user.admin.AddUser
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * The logged-in app for every user: AdminApp for an admin, and the student or committee app for everyone else.
 *
 * Admin is not a session role: it is the role field on the user's document, set in the Firebase console and checked
 * with AdminEventManager.isAdmin, so the session roles are not changed. Only an account already known to be an admin
 * on this phone waits for the server. Everyone else goes straight to their app, so a slow or unreachable server never
 * locks a student out; if the check then says they are an admin, the admin app replaces it.
 *
 * @param role The role the user is acting as, which decides the footer and the pages.
 * @param clubId The club the committee member is acting for, or null for a student.
 * @param startOnClubTab True to open the committee app on the Club tab, after switching to Committee.
 * @param onSignOut Called after the user signs out.
 * @param onRoleChange Called with the new role and club after View As switched them.
 */
@Composable
fun MainApp(
    role: Role,
    clubId: String? = null,
    startOnClubTab: Boolean = false,
    onSignOut: () -> Unit = {},
    onRoleChange: (Role, String?) -> Unit = { _, _ -> }
) {
    val uid = AuthManager.currentUserId()
    val online = rememberIsOnline()
    var admin by remember(uid) { mutableStateOf(SecureSessionStore.wasAdmin(uid)) }
    var verified by remember(uid) { mutableStateOf(false) }
    var error by remember(uid) { mutableStateOf<String?>(null) }
    var retry by remember(uid) { mutableIntStateOf(0) }

    // Asks the server whether this user is an admin, again when the signal comes back or Retry is tapped
    LaunchedEffect(uid, online, retry) {
        error = null
        if (online) {
            val (allowed, failure) = suspendCancellableCoroutine { continuation ->
                AdminEventManager.isAdmin { allowed, failure ->
                    if (continuation.isActive) continuation.resume(allowed to failure)
                }
            }
            if (failure == null) {
                admin = allowed
                verified = true
                SecureSessionStore.saveAdminHint(if (allowed) uid else null)
            } else {
                error = failure
            }
        }
    }

    val signOut: () -> Unit = { AuthManager.logOut(); onSignOut() }
    when {
        !admin -> UserApp(role, clubId, startOnClubTab, onSignOut, onRoleChange)
        // A new ViewModel for each account, so one admin never sees another's approval state
        verified && online -> AdminApp(onSignOut = signOut, vm = remember(uid) { AdminApprovalViewModel() })
        online && error == null -> Box(Modifier.fillMaxSize().systemBarsPadding()) { CircularProgressIndicator() }
        else -> Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Cannot verify access", style = MaterialTheme.typography.headlineSmall)
            Text(error ?: "Connect to the internet to manage event requests.")
            Button(onClick = { retry++ }, enabled = online) { Text("Retry") }
            OutlinedButton(onClick = signOut) { Text("Sign out") }
        }
    }
}

/**
 * The student app or the committee app, chosen by the role. It also sets the reminders of the events the student
 * signed up for again, saves the pages shown offline, and shows each new reminder as a pop-up while the app is open.
 * These only run here, so they never run for an admin.
 *
 * @param role The role the user is acting as, which decides the footer and the pages.
 * @param clubId The club the committee member is acting for, or null for a student.
 * @param startOnClubTab True to open the committee app on the Club tab, after switching to Committee.
 * @param onSignOut Called after the user signs out on the Profile page.
 * @param onRoleChange Called with the new role and club after View As switched them.
 */
@Composable
private fun UserApp(
    role: Role,
    clubId: String?,
    startOnClubTab: Boolean,
    onSignOut: () -> Unit,
    onRoleChange: (Role, String?) -> Unit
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

    //While online, save the profile and events that have not ended, so they can be seen offline
    LaunchedEffect(online, role, clubId) {
        val uid = AuthManager.currentUserId()
        if (online && uid != null) {
            // The club being viewed goes first, so it is saved even if signal is lost soon after
            val current = if (role == Role.COMMITTEE) clubId else null
            if (current != null) {
                OfflineCache.refresh(uid, current)
            }
            // Everyone's own profile
            OfflineCache.refresh(uid, null)
            // Every committee club, so switching still has its events without signal
            for ((_, clubId1) in OfflineCache.load(uid, null)?.committeeClubs ?: emptyList()) {
                OfflineCache.refresh(uid, clubId1)
            }
        }
    }

    //Tell the server about a role switch made without signal
    LaunchedEffect(online) {
        val uid = AuthManager.currentUserId()
        if (online && uid != null && AuthManager.isRoleSwitchWaiting()) {
            try {
                // Committee membership may have been removed while offline
                val stillCommittee = role != Role.COMMITTEE ||
                        MembershipManager.getCommitteeClubs(uid).any { it.clubId == clubId }
                if (stillCommittee) {
                    AuthManager.switchRole(role, clubId) { _, _ -> }
                } else {
                    AuthManager.switchRoleOffline(Role.STUDENT, null)
                    AuthManager.switchRole(Role.STUDENT, null) { _, _ -> }
                    onRoleChange(Role.STUDENT, null)
                }
            } catch (e: Exception) {
                print("Error: $e")
            }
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

    //Scans made before logging in go to the account now logged in. Last, so its message is drawn on top
    SignedOutScans()
}

/**
 * The student app: its own footer (Discover, Calendar, Scan, Clubs, Profile) and the page of the selected tab.
 * Without internet Scan works, Profile shows what is saved on the phone and the other tabs show the offline page.
 *
 * @param role The role the user is acting as.
 * @param clubId The club saved with the session, or null.
 * @param online True while the phone is online.
 * @param popup The reminder to show as a pop-up, or null for none.
 * @param onClosePopup Called when the pop-up is closed.
 * @param onSignOut Called after the user signs out on the Profile page.
 * @param onRoleChange Called with the new role and club after View As switched them.
 */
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
            if (!online && tab == AppTab.Profile) {
                OfflineProfilePage(role = role, clubId = clubId, onRoleChange = onRoleChange)
            } else if (!online && tab != AppTab.Scan) {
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

/**
 * The committee app: its own footer (Events, Calendar, Members, Statistics, Club) and the page of the selected tab.
 * Without internet only Scan Attendance works. An approved event has its own footer, and while one is open this
 * footer is hidden.
 *
 * @param role The role the user is acting as.
 * @param clubId The club the committee member is acting for.
 * @param startOnClubTab True to open on the Club tab, after switching to Committee. Otherwise it opens on Events.
 * @param online True while the phone is online.
 * @param popup The reminder to show as a pop-up, or null for none.
 * @param onClosePopup Called when the pop-up is closed.
 * @param onRoleChange Called with the new role and club after View As switched them.
 */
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

    // In the committee pages the club's events are saved for offline by themselves: at once, and again whenever an
    // event of the club changes, for example when it is approved
    val scope = rememberCoroutineScope()
    DisposableEffect(clubId, online) {
        val uid = AuthManager.currentUserId()
        var stopListening: () -> Unit = {}
        if (online && uid != null && clubId != null) {
            stopListening = ClubManager.listenToClubEvents(clubId) { _, error ->
                if (error == null) {
                    scope.launch { OfflineCache.refresh(uid, clubId) }
                }
            }
        }
        onDispose {
            stopListening()
        }
    }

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
                } else if (!online && tab == CommitteeTab.Events) {
                    OfflineClubEventsPage(clubId = clubId)
                } else if (!online && tab == CommitteeTab.Club) {
                    OfflineClubPage(role = role, clubId = clubId, onRoleChange = onRoleChange)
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
                    CommitteeClubTab(role = role, clubId = clubId, onRoleChange = onRoleChange, onSignOut = onSignOut)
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
private fun CommitteeClubTab(role: Role, clubId: String?, onRoleChange: (Role, String?) -> Unit, onSignOut: () -> Unit) {
    var editingClub by remember { mutableStateOf<Club?>(null) }
    var openedEvent by remember { mutableStateOf<Event?>(null) }
    // Only the club's president (isPresident on their committee membership) can edit the club's details
    var isPresident by remember { mutableStateOf(false) }
    // True while View As asks the server to switch role or club, which shows the loading screen
    var switching by remember { mutableStateOf(false) }

    LaunchedEffect(clubId) {
        Log.d("SwitchClub", "5. Club tab is showing $clubId")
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
        // Only one page is shown: the club's page, or the one opened from it
        Box(Modifier.fillMaxSize().hiddenWhen(editingClub != null || openedEvent != null)) {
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
                            Spacer(Modifier.height(16.dp))
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Button(
                                    onClick = { AuthManager.logOut(); onSignOut() },
                                    modifier = Modifier.size(width = 125.dp, height = 52.dp),
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = Pink, contentColor = Black),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                                    border = BorderStroke(1.5.dp, Navy)
                                ) {
                                    Text("Sign Out", style = SectionTitleStyle, color = Black)
                                }
                            }
                        }
                    )
                }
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

/**
 * The committee Events tab: the club's events, with the bell's notifications, the create event page or one
 * event's details opened on top.
 *
 * @param clubId The club the committee member is acting for, or null if none is picked.
 */
@Composable
private fun CommitteeEventsTab(clubId: String?) {
    var openedEvent by remember { mutableStateOf<Event?>(null) }
    var showNotifications by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var submittedMessage by remember { mutableStateOf<String?>(null) }

    //The events page stays underneath, so going back returns to the same place
    Box(Modifier.fillMaxSize()) {
        ClubEventsPageFirebase(
            clubId = clubId,
            refreshKey = refreshKey,
            modifier = Modifier.hiddenWhen(showNotifications || creating || openedEvent != null),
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
                            refreshKey += 1
                        },
                        //A submitted event is PENDING, so it shows in Pending Approval
                        onSubmitted = {
                            creating = false
                            refreshKey += 1
                            submittedMessage = "Event submitted for approval. It is now under Pending Approval."
                        },
                        //A saved draft shows in Drafts
                        onDraftSaved = {
                            creating = false
                            refreshKey += 1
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
                            refreshKey += 1
                            submittedMessage = if (opened.status == EventStatus.DRAFT) {
                                "Event submitted for approval. It is now under Pending Approval."
                            } else {
                                "Event resubmitted for approval. It is now under Pending Approval."
                            }
                        },
                        onResubmitted = {
                            openedEvent = null
                            refreshKey += 1
                            submittedMessage = "Event resubmitted for approval. It is now under Pending Approval."
                        },
                        onDraftSaved = {
                            openedEvent = null
                            refreshKey += 1
                            submittedMessage = "Draft saved. It is now under Drafts."
                        },
                        onCancelled = {
                            openedEvent = null
                            refreshKey += 1
                            submittedMessage = "Event cancelled."
                        },
                        onDeleted = {
                            openedEvent = null
                            refreshKey += 1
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

/**
 * The admin app: the admin footer and the page of the chosen tab.
 *
 * Event approval - Pending, approved and denied events, where the admin approves or rejects them.
 * Clubs          - Every club, with Add Club, and each club's page with Edit and its committee.
 * Users          - Add a user, with the existing users listed below.
 * Schools        - Add a school or a course, picked with the dropdown at the top.
 *
 * @param onSignOut Called when Sign Out is tapped on the Event approval tab.
 * @param vm Checks the user is an admin, loads the events and saves the decisions.
 */
@Composable
private fun AdminApp(onSignOut: () -> Unit, vm: AdminApprovalViewModel) {
    var tab by rememberSaveable { mutableStateOf(AdminTab.Events) }

    Scaffold(
        bottomBar = { AdminNavigationBar(selected = tab, onSelect = { picked -> tab = picked }) },
        //Header already handles the status bar, so don't add top padding here
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                AdminTab.Events -> {
                    AdminApprovalScreen(onSignOut = onSignOut, vm = vm)
                }
                AdminTab.Clubs -> {
                    AdminClubsTab()
                }
                AdminTab.Users -> {
                    AdminPage(title = "User Management") {
                        AddUser(Modifier.weight(1f))
                    }
                }
                AdminTab.Schools -> {
                    SchoolsAndCoursesTab()
                }
            }
        }
    }
}

/**
 * The admin Clubs tab. The list shows the active or the inactive clubs, picked at the top, and has an Add Club
 * button. Tapping a club opens its page, the same profile students see but with Edit, then its status with Make
 * Active or Make Inactive, and its committee and members.
 */
@Composable
private fun AdminClubsTab() {
    var clubs by remember { mutableStateOf<List<Club>>(emptyList()) }
    var activeFlags by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var showActive by rememberSaveable { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(true) }
    var memberCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var openedClubId by remember { mutableStateOf<String?>(null) }
    var editingClub by remember { mutableStateOf<Club?>(null) }
    var adding by remember { mutableStateOf(false) }
    // Goes up when a club is made active, so its committee and members load again, now empty
    var peopleVersion by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    //Listen to every club and its status while the tab is open, so a new or changed club shows straight away
    DisposableEffect(Unit) {
        val stopListening = ClubManager.listenToClubs { loadedClubs, error ->
            isLoading = false
            if (error == null) {
                clubs = loadedClubs
            }
        }
        val stopFlags = AdminClubManager.listenToActiveFlags { flags, error ->
            if (error == null) {
                activeFlags = flags
            }
        }
        onDispose {
            stopListening()
            stopFlags()
        }
    }
    LaunchedEffect(openedClubId == null) {
        try {
            memberCounts = MembershipManager.getMemberCounts()
        } catch (e: Exception) {
            print("Error: $e")
        }
    }

    val opened = openedClubId
    val editing = editingClub
    if (adding) {
        AddClubPage(
            onBack = { adding = false },
            onAdded = { clubId ->
                adding = false
                openedClubId = clubId
            }
        )
    } else if (editing != null) {
        //The club page keeps listening to its club, so it shows the saved details after going back
        ClubEditPage(
            club = editing,
            onBack = { editingClub = null },
            onSaved = { editingClub = null }
        )
    } else if (opened != null) {
        ClubPageFirebase(
            clubId = opened,
            onBack = { openedClubId = null },
            canEdit = true,
            showEdit = true,
            onEdit = { club -> editingClub = club },
            footer = {
                val clubName = clubs.firstOrNull { club -> club.id == opened }?.name ?: "this club"
                AdminClubStatus(
                    clubName = clubName,
                    isActive = activeFlags[opened] == true,
                    onChange = { active, done ->
                        scope.launch {
                            try {
                                AdminClubManager.setActive(opened, active)
                                peopleVersion++
                                done(null)
                            } catch (e: Exception) {
                                done(e.message ?: "Could not change the club's status")
                            }
                        }
                    }
                )
                key(peopleVersion) {
                    AdminClubCommittee(clubId = opened)
                }
            }
        )
    } else {
        Box(Modifier.fillMaxSize()) {
            ViewAllClubsPage(
                clubs = ClubRules.withStatus(clubs, activeFlags, showActive),
                isLoading = isLoading,
                memberCounts = memberCounts,
                onClubClick = { club -> openedClubId = club.id },
                title = if (showActive) "Active Clubs" else "Inactive Clubs",
                belowSearch = {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = showActive,
                            onClick = { showActive = true },
                            label = { Text("Active") }
                        )
                        FilterChip(
                            selected = !showActive,
                            onClick = { showActive = false },
                            label = { Text("Inactive") }
                        )
                    }
                }
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
            ) {
                PillButton(text = "Add Club", onClick = { adding = true })
            }
        }
    }
}

/**
 * The Schools and Courses tab: a dropdown at the top picks Add School or Add Course.
 */
@Composable
private fun SchoolsAndCoursesTab() {
    val options = listOf("Schools", "Courses")
    var picked by rememberSaveable { mutableIntStateOf(0) }

    AdminPage(title = "Schools and Courses") {
        Dropdown(
            selected = options[picked],
            options = options,
            onSelect = { index -> picked = index },
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp)
        )
        if (picked == 0) {
            AddSchool(Modifier.weight(1f))
        } else {
            AddCourse(Modifier.weight(1f))
        }
    }
}

/**
 * An admin page with the app's header and its title, so every admin tab looks like the rest of the app.
 *
 * @param title The page title shown in the header.
 * @param content The page below the header.
 */
@Composable
private fun AdminPage(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(White)
    ) {
        Header(title = title)
        content()
    }
}

/**
 * The app for someone who is not logged in: the student footer, where Scan Attendance works and every other tab asks
 * the user to log in. Without internet the other tabs show the offline page.
 *
 * @param onGoToLogin Called when the user taps the button to log in.
 */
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
    ScanPage()
}

/**
 * A page opened on top of a tab: an event's details or a club's page.
 *
 * EventPage - One event's details.
 * ClubPage  - One club's page.
 */
private sealed class OpenPage {

    /**
     * One event's details.
     *
     * @property event The event.
     * @property club The club that holds the event, or null if it is not known.
     */
    data class EventPage(val event: Event, val club: Club?) : OpenPage()

    /**
     * One club's page.
     *
     * @property clubId Id of the club.
     */
    data class ClubPage(val clubId: String) : OpenPage()
}

/**
 * Shows the opened pages on top of each other, so back always returns to the page before.
 * Event Details can open its club, and a club page can open its events.
 *
 * @param pages The opened pages, the last one on top.
 * @param onOpen Called with the next page to open on top.
 * @param onClose Called to close the top page.
 */
@Composable
private fun OpenPages(pages: List<OpenPage>, onOpen: (OpenPage) -> Unit, onClose: () -> Unit) {
    for ((index, page) in pages.withIndex()) {
        key(page) {
            // Only the newest page is shown, the ones before it are kept for going back
            Box(Modifier.fillMaxSize().hiddenWhen(index != pages.lastIndex)) {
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
}

/**
 * Adds a page on top of the opened pages.
 *
 * @param pages The opened pages, the last one on top.
 * @param page The page to open.
 * @return The pages with the new page on top. The list given is not changed.
 */
private fun withPage(pages: List<OpenPage>, page: OpenPage): List<OpenPage> {
    val updated = pages.toMutableList()
    updated.add(page)
    return updated
}

/**
 * Closes the page on top of the opened pages.
 *
 * @param pages The opened pages, the last one on top.
 * @return The pages without the top one. The list given is not changed, and an empty list stays empty.
 */
private fun withoutTop(pages: List<OpenPage>): List<OpenPage> {
    if (pages.isEmpty()) {
        return pages
    }
    return pages.subList(0, pages.size - 1).toList()
}

/**
 * The student Discover tab: the Discover page, with events, clubs and the bell's notifications opened on top.
 */
@Composable
private fun DiscoverTab() {
    var pages by remember { mutableStateOf<List<OpenPage>>(emptyList()) }
    var showNotifications by remember { mutableStateOf(false) }

    //Discover stays underneath, so going back returns to the same row or See all page
    Box(Modifier.fillMaxSize()) {
        DiscoverPageFirebase(
            modifier = Modifier.hiddenWhen(showNotifications || pages.isNotEmpty()),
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

/**
 * The student Profile tab: the Profile page, with events and clubs opened on top.
 *
 * @param role The role the user is acting as.
 * @param clubId The club saved with the session, or null.
 * @param onRoleChange Called with the new role and club after View As switched them.
 * @param onSignOut Called after the user signs out.
 */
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
            modifier = Modifier.hiddenWhen(pages.isNotEmpty()),
            role = role,
            clubId = clubId,
            onRoleChange = onRoleChange,
            onSignOut = onSignOut,
            onEventClick = { picked, club -> pages = withPage(pages, OpenPage.EventPage(picked, club)) }
        )
        OpenPages(pages, onOpen = { page -> pages = withPage(pages, page) }, onClose = { pages = withoutTop(pages) })
    }
}

/**
 * The Clubs tab: the list of every active club, with clubs and events opened on top. Inactive clubs are not shown.
 * It listens to the clubs while open, and loads the clubs the user joined and the member counts again whenever the
 * list is shown.
 * Used by the student app. The admin app has its own, AdminClubsTab.
 */
@Composable
private fun ClubsTab() {
    var clubs by remember { mutableStateOf<List<Club>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var pages by remember { mutableStateOf<List<OpenPage>>(emptyList()) }
    var joinedClubIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var memberCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    //Listen to the active clubs while the Clubs tab is open, so a new, changed or deactivated club shows straight away
    DisposableEffect(Unit) {
        val stopListening = ClubManager.listenToClubs(activeOnly = true) { loadedClubs, error ->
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
        Box(Modifier.fillMaxSize().hiddenWhen(pages.isNotEmpty())) {
            ViewAllClubsPage(
                clubs = clubs,
                isLoading = isLoading,
                joinedClubIds = joinedClubIds,
                memberCounts = memberCounts,
                onClubClick = { club -> pages = withPage(pages, OpenPage.ClubPage(club.id)) }
            )
        }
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