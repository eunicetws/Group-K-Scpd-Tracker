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
import com.example.myapplication.ui.events.DiscoverPageFirebase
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

    var discoverPage: @Composable () -> Unit = { ComingSoon("Discover") }
    val calendarPage: @Composable () -> Unit = { ComingSoon("Calendar") }
    var scanPage: @Composable () -> Unit = { ComingSoon("Scan QR") }
    var clubsPage: @Composable () -> Unit = { ClubsTab() }
    val profilePage: @Composable () -> Unit = { Profile(role = role, clubId = clubId, onRoleChange = onRoleChange, onSignOut = onSignOut) }

    if (role == Role.STUDENT) {
        discoverPage = { DiscoverPageFirebase() }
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

//clubs tab shows the list, or one club's details, after tapping it
@Composable
private fun ClubsTab() {
    val vm: ClubsViewModel = viewModel()
    val clubs by vm.clubs.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    val selectedClub by vm.selectedClub.collectAsState()
    val events by vm.events.collectAsState()
    var selectedId by remember { mutableStateOf<String?>(null) }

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
        BackHandler { selectedId = null }
        ClubDetailPage(
            club = selectedClub,
            events = events,
            onBack = { selectedId = null }
        )
    }
}
