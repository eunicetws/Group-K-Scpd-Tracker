/*
 * The SCPD approval pages, for accounts with the ADMIN role: Pending Approval, Approved and Denied laid out like
 * Discover, See all listing each event with when it was created, and an event's page, the same as the
 * committee's, where the admin types a comment and approves or rejects.
 * Used by the Event approval tab of AdminApp. The deciding is done by AdminApprovalViewModel.
 */
package com.example.myapplication.ui.events.admin

import com.example.myapplication.ui.theme.boxColors
import com.example.myapplication.ui.events.component.SectionDivider
import com.example.myapplication.ui.events.component.DetailRow
import com.example.myapplication.ui.events.club.ClubEventReadOnlyPage
import com.example.myapplication.login.authentication.AuthManager
import com.example.myapplication.events.properties.FileUpload
import com.example.myapplication.events.ParticipantsManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.myapplication.clubs.ClubManager
import com.example.myapplication.clubs.properties.Club
import com.example.myapplication.events.AdminEventManager
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.attendance.admin.AdminAttendancePage
import com.example.myapplication.ui.components.Header
import com.example.myapplication.ui.events.component.EventRow
import com.example.myapplication.ui.events.component.PillButton
import com.example.myapplication.ui.events.component.SeeAllEventsPage
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.White

/**
 * The three rows of the approval page.
 *
 * PENDING  - Events waiting for a decision.
 * APPROVED - Events already approved.
 * DENIED   - Events already rejected.
 *
 * @property title The row's title.
 * @property status The status of the events the row lists.
 * @property empty What the row says when it has no events.
 */
private enum class ReviewSection(val title: String, val status: EventStatus, val empty: String) {
    PENDING("Pending Approval", EventStatus.PENDING, "No events waiting for approval"),
    APPROVED("Approved", EventStatus.APPROVED, "No approved events yet"),
    DENIED("Denied", EventStatus.REJECTED, "No denied events")
}

/**
 * Loads the events, clubs and posters, and shows the approval pages.
 *
 * @param onSignOut Called when Sign Out is tapped.
 * @param vm Checks the user is an admin, loads the events and saves the decisions.
 */
@Composable
fun AdminApprovalScreen(onSignOut: () -> Unit, vm: AdminApprovalViewModel = viewModel()) {
    var clubs by remember { mutableStateOf<Map<String, Club>>(emptyMap()) }
    var posters by remember { mutableStateOf<Map<String, PosterUpload>>(emptyMap()) }

    LaunchedEffect(Unit) {
        vm.start()
        try {
            clubs = ClubManager.getAllClubs()
        } catch (e: Exception) {
            print("Error: $e")
        }
    }
    // New and changed events show by themselves, without Refresh
    DisposableEffect(vm.ui.isAdmin) {
        var stopListening: () -> Unit = {}
        if (vm.ui.isAdmin) {
            stopListening = AdminEventManager.listenForReviewEvents { events, error ->
                if (error == null) {
                    vm.show(events)
                }
            }
        }
        onDispose { stopListening() }
    }
    LaunchedEffect(vm.ui.events.map { it.id }) {
        for ((id) in vm.ui.events) {
            if (id !in posters) {
                try {
                    val poster = EventManager.getFirstPoster(id)
                    if (poster != null) {
                        posters = posters + (id to poster)
                    }
                } catch (e: Exception) {
                    print("Error: $e")
                }
            }
        }
    }

    AdminApprovalPage(
        state = vm.ui,
        clubs = clubs,
        posters = posters,
        onRefresh = vm::refresh,
        onApprove = vm::approve,
        onReject = vm::reject,
        onReasonChange = vm::onReasonChange,
        onOpen = vm::open,
        onSignOut = onSignOut
    )
}

/**
 * The approval pages as they look, with no Firebase.
 *
 * @param state The events and what is being done with them.
 * @param clubs Every club by its id.
 * @param posters Each event's first poster by the event id.
 * @param onRefresh Loads the events again.
 * @param onApprove Called with the event to approve.
 * @param onReject Called with the event to reject.
 * @param onReasonChange Called as the comment is typed.
 * @param onOpen Called when an event is opened.
 * @param onSignOut Called when Sign Out is tapped.
 */
@Composable
fun AdminApprovalPage(
    state: AdminApprovalUiState,
    clubs: Map<String, Club>,
    posters: Map<String, PosterUpload>,
    onRefresh: () -> Unit,
    onApprove: (Event) -> Unit,
    onReject: (Event) -> Unit,
    onReasonChange: (String) -> Unit,
    onOpen: () -> Unit,
    onSignOut: () -> Unit
) {
    var seeAll by remember { mutableStateOf<ReviewSection?>(null) }
    var openedId by remember { mutableStateOf<String?>(null) }
    // True while the opened event's attendance is shown on top of it
    var showAttendance by remember { mutableStateOf(false) }
    // Looked up each time, so a decision shows on the open page straight away
    val opened = state.events.firstOrNull { it.id == openedId }
    val newestFirst = EventRules.sortByRecent(state.events, true)
    val section = seeAll
    val open: (Event) -> Unit = { picked ->
        onOpen()
        openedId = picked.id
    }

    if (opened != null && showAttendance) {
        AdminAttendancePage(eventId = opened.id, title = opened.title, onBack = { showAttendance = false })
    } else if (opened != null) {
        BackHandler { openedId = null }
        ReviewEventPage(
            event = opened,
            club = clubs[opened.clubId],
            state = state,
            onBack = { openedId = null },
            onReasonChange = onReasonChange,
            onApprove = { onApprove(opened) },
            onReject = { onReject(opened) },
            onAttendance = { showAttendance = true }
        )
    } else if (section != null) {
        BackHandler { seeAll = null }
        SeeAllEventsPage(
            title = section.title,
            events = newestFirst,
            filter = { event -> event.status == section.status },
            clubs = clubs,
            posters = posters,
            joinedClubIds = emptySet(),
            onBack = { seeAll = null },
            onEventClick = open,
            showCreated = true
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(White)
        ) {
            Header()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 20.dp, bottom = 20.dp)
            ) {
                StateMessage(state)
                if (!state.checking && state.isAdmin) {
                    for (row in ReviewSection.entries) {
                        EventRow(
                            title = row.title,
                            events = newestFirst,
                            filter = { event -> event.status == row.status },
                            clubs = clubs,
                            posters = posters,
                            emptyText = row.empty,
                            onSeeAll = { seeAll = row },
                            onEventClick = open
                        )
                        Spacer(Modifier.height(28.dp))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                ) {
                    PillButton(text = "Refresh", onClick = onRefresh, enabled = !state.loading)
                    PillButton(text = "Sign Out", onClick = onSignOut)
                }
            }
        }
    }

    DelayedLoading(isLoading = state.checking || state.loading)
}

/**
 * What happened last, in red if it went wrong. Shows nothing when there is no message.
 *
 * @param state The approval pages' state, holding the message.
 */
@Composable
private fun StateMessage(state: AdminApprovalUiState) {
    val message = state.message ?: return
    Text(
        message,
        style = if (state.messageIsError) ErrorStyle else BodyStyle,
        modifier = Modifier.padding(end = 20.dp, bottom = 12.dp)
    )
}

/**
 * One event as the admin reviews it: the committee's page of the event with its posters and files, then the
 * comment box, who reviewed it, and Approve and Reject while it is pending. Only the comment can be edited, the
 * name and email are the admin's own.
 *
 * @param event The event.
 * @param club The club that holds the event, or null if it is not known.
 * @param state The approval pages' state, holding the comment and what is being saved.
 * @param onBack Called when back is tapped.
 * @param onReasonChange Called as the comment is typed.
 * @param onApprove Called when Approve is tapped.
 * @param onReject Called when Reject is tapped.
 * @param onAttendance Called when Attendance and points is tapped, shown for an approved event.
 */
@Composable
private fun ReviewEventPage(
    event: Event,
    club: Club?,
    state: AdminApprovalUiState,
    onBack: () -> Unit,
    onReasonChange: (String) -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onAttendance: () -> Unit
) {
    val preview = LocalInspectionMode.current
    var posters by remember(event.id) { mutableStateOf<List<PosterUpload>>(emptyList()) }
    var files by remember(event.id) { mutableStateOf<List<FileUpload>>(emptyList()) }
    var participants by remember(event.id) { mutableStateOf<Int?>(null) }
    var adminName by remember { mutableStateOf("") }
    var problem by remember(event.id) { mutableStateOf<String?>(null) }
    val adminEmail = if (preview) "" else AuthManager.currentUser?.email.orEmpty()

    LaunchedEffect(event.id) {
        if (preview) {
            return@LaunchedEffect
        }
        val uid = AuthManager.currentUserId()
        if (uid != null) {
            AuthManager.getUserDetails(uid) { details, _ -> adminName = details?.name.orEmpty() }
        }
        try {
            posters = EventManager.getPosters(event.id)
            files = EventManager.getFiles(event.id)
            if (event.status == EventStatus.APPROVED) {
                participants = ParticipantsManager.countAttended(event.id)
            }
        } catch (e: Exception) {
            print("Error: $e")
            problem = e.message
        }
    }

    ClubEventReadOnlyPage(
        event = event,
        posters = posters,
        files = files,
        club = club,
        actualParticipants = participants,
        message = problem,
        onBack = onBack,
        review = {
            val pending = event.status == EventStatus.PENDING
            val rejected = event.status == EventStatus.REJECTED
            SectionDivider()
            DetailRow("Comments", state.reasonError) {
                if (pending) {
                    OutlinedTextField(
                        value = state.reason,
                        onValueChange = onReasonChange,
                        placeholder = { Text("Write your comments here", style = HintStyle) },
                        colors = boxColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(event.rejectionReason ?: "-", style = BodyStyle)
                }
            }
            SectionDivider()
            var reviewerLabel = "Approved By"
            if (rejected) {
                reviewerLabel = "Denied By"
            }
            // While waiting it is who is deciding now, afterwards who did
            DetailRow(reviewerLabel, null) {
                Text(if (pending) adminName else event.reviewedByName ?: "-", style = BodyStyle)
            }
            DetailRow("Email", null) {
                Text(if (pending) adminEmail else event.reviewedByEmail ?: "-", style = BodyStyle)
            }
            Spacer(Modifier.height(16.dp))
            StateMessage(state)
            if (pending) {
                val busy = state.busyEventId != null
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PillButton(text = if (busy) "Working…" else "Approve", onClick = onApprove, enabled = !busy)
                    PillButton(text = "Reject", onClick = onReject, enabled = !busy)
                }
                Spacer(Modifier.height(12.dp))
            }
            if (event.status == EventStatus.APPROVED) {
                PillButton(text = "Attendance and points", onClick = onAttendance)
                Spacer(Modifier.height(12.dp))
            }
        }
    )
}
