/*
 * Committee: the club's events, in rows for Drafts, Pending Approval, Approved and Denied, with + to create one.
 * Each row opens its See all page. Used by mainApp for the committee Events tab.
 */
package com.example.myapplication.ui.events.club

import com.example.myapplication.ui.offline.OfflineSection
import com.example.myapplication.ui.events.component.EventRow
import com.example.myapplication.ui.events.component.SeeAllEventsPage
import com.example.myapplication.ui.events.component.SeeAllSection
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.components.HeaderDiscover
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.White

/**
 * The club's Events page for committee. Shows the club's events in four rows by status:
 * Drafts, Pending Approval, Approved and Denied.
 *
 * @param events Every event of the club.
 * @param posters The first poster of each event, by event id.
 * @param modifier Layout changes from the caller.
 * @param message Error to show.
 * @param onBellClick Called when the bell is tapped.
 * @param onSeeAll Called with the row to open as See all.
 * @param onEventClick Called with the event that was tapped.
 * @param onCreateClick Called when + is tapped.
 * @param offlineNote Null while online. Without signal, the note to show at the top: only approved events are shown
 * and no event can be made.
 */
@Composable
fun DraftPage(
    events: List<Event>,
    posters: Map<String, PosterUpload>,
    modifier: Modifier = Modifier,
    message: String? = null,
    onBellClick: () -> Unit = {},
    onSeeAll: (SeeAllSection) -> Unit = {},
    onEventClick: (Event) -> Unit = {},
    onCreateClick: () -> Unit = {},
    offlineNote: String? = null
) {
    // Approved events are listed by start date, newest first
    val newestFirst = events.sortedByDescending { event -> event.startTime }

    // Each row's filter, shared with its See all page
    val drafts: (Event) -> Boolean = { event -> EventRules.isDraft(event) }
    val pending: (Event) -> Boolean = { event -> EventRules.isPending(event) }
    val approved: (Event) -> Boolean = { event -> EventRules.isApproved(event) }
    val denied: (Event) -> Boolean = { event -> EventRules.isDenied(event) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(White)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            HeaderDiscover(onBellClick = onBellClick)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 20.dp, bottom = 80.dp)
            ) {
                if (message != null) {
                    Text(message, style = ErrorStyle, modifier = Modifier.padding(end = 20.dp, bottom = 12.dp))
                }
                if (offlineNote != null) {
                    Text(offlineNote, style = ErrorStyle, modifier = Modifier.padding(end = 20.dp, bottom = 12.dp))
                }

                if (offlineNote == null) {
                    Text("Club committee dashboard", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall)
                    Button(onClick = onCreateClick, modifier = Modifier.fillMaxWidth().padding(end = 20.dp)) {
                        Text("Create event / request points")
                    }
                    OutlinedButton(
                        onClick = { onSeeAll(SeeAllSection("Pending Approval", events, pending)) },
                        modifier = Modifier.fillMaxWidth().padding(end = 20.dp)
                    ) { Text("Track approval requests") }
                    OutlinedButton(
                        onClick = { onSeeAll(SeeAllSection("Approved events - select an event", newestFirst, approved)) },
                        modifier = Modifier.fillMaxWidth().padding(end = 20.dp)
                    ) { Text("Manage event attendance") }
                    Spacer(Modifier.height(16.dp))
                    EventRow(
                        title = "Drafts",
                        events = events,
                        filter = drafts,
                        clubs = emptyMap(),
                        posters = posters,
                        emptyText = "No drafts yet",
                        onSeeAll = { onSeeAll(SeeAllSection("Drafts", events, drafts)) },
                        onEventClick = onEventClick
                    )
                } else {
                    OfflineSection("Drafts", "your drafts")
                }
                Spacer(Modifier.height(28.dp))
                if (offlineNote == null) {
                    EventRow(
                        title = "Pending Approval",
                        events = events,
                        filter = pending,
                        clubs = emptyMap(),
                        posters = posters,
                        emptyText = "No events waiting for approval",
                        onSeeAll = { onSeeAll(SeeAllSection("Pending Approval", events, pending)) },
                        onEventClick = onEventClick
                    )
                } else {
                    OfflineSection("Pending Approval", "events waiting for approval")
                }
                Spacer(Modifier.height(28.dp))
                EventRow(
                    title = "Approved",
                    events = newestFirst,
                    filter = approved,
                    clubs = emptyMap(),
                    posters = posters,
                    emptyText = "No approved events yet",
                    onSeeAll = { onSeeAll(SeeAllSection("Approved", newestFirst, approved)) },
                    onEventClick = onEventClick
                )
                Spacer(Modifier.height(28.dp))
                if (offlineNote == null) {
                    EventRow(
                        title = "Denied",
                        events = events,
                        filter = denied,
                        clubs = emptyMap(),
                        posters = posters,
                        emptyText = "No denied events",
                        onSeeAll = { onSeeAll(SeeAllSection("Denied", events, denied)) },
                        onEventClick = onEventClick
                    )
                } else {
                    OfflineSection("Denied", "denied events")
                }
            }
        }

        // Making an event needs signal
        if (offlineNote == null) {
            FloatingActionButton(
                onClick = onCreateClick,
                shape = CircleShape,
                containerColor = Navy,
                contentColor = White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.icon_document_add),
                    contentDescription = "Create event",
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

/**
 * Loads the club's events and first posters from Firestore, and shows a row's See all page on top.
 *
 * @param clubId The club the committee member is acting for.
 * @param refreshKey Change it to load again.
 * @param modifier Layout changes from the caller.
 * @param onBellClick Called when the bell is tapped.
 * @param onEventClick Called with the event that was tapped.
 * @param onCreateClick Called when + is tapped.
 */
@Composable
fun ClubEventsPageFirebase(
    clubId: String?,
    refreshKey: Int,
    modifier: Modifier = Modifier,
    onBellClick: () -> Unit = {},
    onEventClick: (Event) -> Unit = {},
    onCreateClick: () -> Unit = {}
) {
    val inPreviewPane = LocalInspectionMode.current
    var events by remember { mutableStateOf<List<Event>>(emptyList()) }
    var posters by remember { mutableStateOf<Map<String, PosterUpload>>(emptyMap()) }
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var seeAll by remember { mutableStateOf<SeeAllSection?>(null) }

    LaunchedEffect(clubId, refreshKey) {
        if (inPreviewPane) {
            loading = false
            return@LaunchedEffect
        }
        if (clubId == null) {
            message = "No club selected"
            loading = false
            return@LaunchedEffect
        }

        loading = true
        // Load the club's events
        var loadedEvents = listOf<Event>()
        var error: String? = null
        try {
            loadedEvents = EventManager.getClubEvents(clubId)
        } catch (e: Exception) {
            print("Error: $e")
            error = e.message
        }
        events = loadedEvents
        message = error
        loading = false

        // Then each event's first poster
        for (event in loadedEvents) {
            try {
                val poster = EventManager.getFirstPoster(event.id)
                if (poster != null) {
                    val updated = posters.toMutableMap()
                    updated[event.id] = poster
                    posters = updated
                }
            } catch (e: Exception) {
                print("Error: $e")
            }
        }
    }

    // Show a row's See all page, or the Events page
    val section = seeAll
    Box(modifier.fillMaxSize()) {
        if (section != null) {
            BackHandler { seeAll = null }
            SeeAllEventsPage(
                title = section.title,
                onBack = { seeAll = null },
                events = section.events,
                filter = section.filter,
                clubs = emptyMap(),
                posters = posters,
                joinedClubIds = emptySet(),
                onEventClick = onEventClick
            )
        } else {
            DraftPage(
                events = events,
                posters = posters,
                message = message,
                onBellClick = onBellClick,
                onSeeAll = { picked -> seeAll = picked },
                onEventClick = onEventClick,
                onCreateClick = onCreateClick
            )
        }

        DelayedLoading(isLoading = loading)
    }
}

// Sample events with every status, for the previews
private fun sampleClubEvents(): List<Event> {
    return listOf(
        Event(id = "1", clubId = "music", title = "Jazz Night", status = EventStatus.DRAFT),
        Event(id = "2", clubId = "music", title = "Band Showcase", status = EventStatus.DRAFT),
        Event(id = "3", clubId = "music", title = "Music Festival", status = EventStatus.PENDING),
        Event(id = "4", clubId = "music", title = "Music Festival 2", status = EventStatus.APPROVED),
        Event(id = "5", clubId = "music", title = "Halloween Party", status = EventStatus.APPROVED),
        Event(id = "6", clubId = "music", title = "Rock Night", status = EventStatus.REJECTED)
    )
}

@Preview(name = "Club events", showBackground = true, heightDp = 800)
@Composable
fun DraftPagePreview() {
    MyApplicationTheme {
        DraftPage(events = sampleClubEvents(), posters = emptyMap())
    }
}

@Preview(name = "Club events - empty", showBackground = true, heightDp = 800)
@Composable
fun DraftPageEmptyPreview() {
    MyApplicationTheme {
        DraftPage(events = emptyList(), posters = emptyMap())
    }
}