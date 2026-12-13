/*
 * The pages shown without signal to someone who is logged in, in the same layout as online, from what is saved on
 * the phone: the student's Profile page and the committee's Events and Club pages. Used by mainApp.
 */
package com.example.myapplication.ui.offline

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.example.myapplication.Format
import com.example.myapplication.Role
import com.example.myapplication.clubs.MembershipManager
import com.example.myapplication.events.properties.Event
import com.example.myapplication.login.authentication.AuthManager
import com.example.myapplication.offline.OfflineCache
import com.example.myapplication.offline.properties.OfflineData
import com.example.myapplication.ui.attendance.club.AttendanceTab
import com.example.myapplication.ui.club.component.ClubDetailPage
import com.example.myapplication.ui.components.Header
import com.example.myapplication.ui.components.hiddenWhen
import com.example.myapplication.ui.events.club.DraftPage
import com.example.myapplication.ui.events.component.SeeAllEventsPage
import com.example.myapplication.ui.events.component.SeeAllSection
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.White
import com.example.myapplication.ui.user.ProfileContent
import com.example.myapplication.ui.user.ViewAsSection
import com.example.myapplication.user.ProfileRules

/**
 * A part of a page that needs signal: its title with why it is not shown.
 *
 * @param title The part's usual title.
 * @param what What reconnecting brings back, for example "your drafts".
 * @param modifier Layout changes from the caller.
 */
@Composable
fun OfflineSection(title: String, what: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Text(title, style = SectionTitleStyle)
        Spacer(Modifier.height(8.dp))
        Text("Not available offline. Reconnect to view $what.", style = HintStyle)
    }
}

/**
 * The note saying the page comes from the phone.
 *
 * @param data What is saved, or null if nothing is.
 * @return When it was last updated.
 */
private fun offlineNote(data: OfflineData?): String {
    if (data == null) {
        return "You're offline. Nothing is saved on this phone yet."
    }
    return "You're offline. \n Last updated " + Format.formatTime(data.savedAt)
}

/**
 * The student's Profile page without signal: their details and View As. The event sections need signal, and signing
 * out is hidden so they are not locked out.
 *
 * @param role The role the user is acting as.
 * @param clubId The committee club, or null for a student.
 * @param onRoleChange Called with the new role and club after View As switched them.
 */
@Composable
fun OfflineProfilePage(role: Role, clubId: String?, onRoleChange: (Role, String?) -> Unit) {
    val preview = LocalInspectionMode.current
    val uid = if (preview) null else AuthManager.currentUserId()
    val data = remember(uid) { if (uid == null) null else OfflineCache.load(uid, null) }
    val clubs = data?.clubs ?: emptyMap()
    var pickClub by remember { mutableStateOf(false) }
    var message = ""
    if (data?.profile == null) {
        message = "You're offline. Connect once so your profile can be saved on this phone."
    } else if (pickClub) {
        message = ProfileRules.PICK_CLUB
    }

    val committeeClubs = data?.committeeClubs ?: emptyList()
    val switchTo: (Role, String?) -> Unit = { newRole, newClubId ->
        AuthManager.switchRoleOffline(newRole, newClubId)
        onRoleChange(newRole, newClubId)
    }

    ProfileContent(
        profile = data?.profile,
        message = message,
        modifier = Modifier.fillMaxSize(),
        role = role,
        clubId = clubId,
        committeeClubs = committeeClubs,
        clubNames = clubs.mapValues { it.value.name },
        onRoleChange = { picked ->
            if (picked != role) {
                if (ProfileRules.mustPickClub(picked, committeeClubs)) {
                    pickClub = true
                } else {
                    var pickedClubId: String? = null
                    if (picked == Role.COMMITTEE) {
                        pickedClubId = MembershipManager.pickClub(clubId, committeeClubs)
                    }
                    switchTo(picked, pickedClubId)
                }
            }
        },
        onClubChange = { pickedClubId ->
            if (pickedClubId != clubId) {
                switchTo(Role.COMMITTEE, pickedClubId)
            }
        },
        offlineNote = offlineNote(data)
    )
}

/**
 * The committee's Events page without signal. Only approved events that have not ended can be viewed, newest start date first;
 * tapping one opens its attendance QR. Drafts, pending and denied events need signal.
 *
 * @param clubId The club the committee member is acting for.
 */
@Composable
fun OfflineClubEventsPage(clubId: String?) {
    val preview = LocalInspectionMode.current
    val uid = if (preview) null else AuthManager.currentUserId()
    val data = remember(uid, clubId) { if (uid == null) null else OfflineCache.load(uid, clubId) }
    var seeAll by remember { mutableStateOf<SeeAllSection?>(null) }
    var opened by remember { mutableStateOf<Event?>(null) }

    val events = data?.events ?: emptyList()

    DraftPage(
        modifier = Modifier.hiddenWhen(seeAll != null || opened != null),
        events = events,
        posters = emptyMap(),
        offlineNote = offlineNote(data),
        onSeeAll = { picked -> seeAll = picked },
        onEventClick = { picked -> opened = picked }
    )

    val section = seeAll
    if (section != null) {
        BackHandler { seeAll = null }
        SeeAllEventsPage(
            modifier = Modifier.hiddenWhen(opened != null),
            title = section.title,
            onBack = { seeAll = null },
            events = section.events,
            filter = section.filter,
            clubs = emptyMap(),
            posters = emptyMap(),
            joinedClubIds = emptySet(),
            onEventClick = { picked -> opened = picked }
        )
    }

    val event = opened
    if (event != null) {
        BackHandler { opened = null }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(White)
        ) {
            AttendanceTab(event = event, modifier = Modifier.weight(1f), onBack = { opened = null })
        }
    }
}

/**
 * The committee's Club tab without signal: the club page as saved on the phone, without its events, with View As
 * under it.
 *
 * @param role The role the user is acting as.
 * @param clubId The club the committee member is acting for.
 * @param onRoleChange Called with the new role and club after View As switched them.
 */
@Composable
fun OfflineClubPage(role: Role, clubId: String?, onRoleChange: (Role, String?) -> Unit) {
    val preview = LocalInspectionMode.current
    val uid = if (preview) null else AuthManager.currentUserId()
    val data = remember(uid, clubId) { if (uid == null) null else OfflineCache.load(uid, clubId) }
    val club = data?.clubs?.get(clubId)

    val viewAs: @Composable () -> Unit = {
        Text(offlineNote(data), style = HintStyle)
        Spacer(Modifier.height(12.dp))
        ViewAsSection(role = role, clubId = clubId, onRoleChange = onRoleChange, offline = true)
    }

    if (club == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(White),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Header()
            Spacer(Modifier.height(24.dp))
            viewAs()
        }
        return
    }

    ClubDetailPage(
        club = club,
        events = emptyList(),
        onBack = {},
        showBack = false,
        canEdit = true,
        showEdit = false,
        footer = viewAs,
        showEvents = false
    )
}
