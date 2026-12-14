/*
 * The Attendance History page: every event the user scanned for, and whether it was recorded. Opened from the
 * Pending Attendance button on the Scan page.
 */
package com.example.myapplication.ui.attendance.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.Filter
import com.example.myapplication.attendance.ScanQueue
import com.example.myapplication.attendance.properties.AttendanceHistory
import com.example.myapplication.attendance.properties.HistoryEntry
import com.example.myapplication.attendance.properties.HistoryStatus
import com.example.myapplication.clubs.ClubManager
import com.example.myapplication.clubs.properties.Club
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.ParticipantsManager
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.login.authentication.AuthManager
import com.example.myapplication.offline.OfflineCache
import com.example.myapplication.ui.club.component.ClubLogo
import com.example.myapplication.ui.components.Header
import com.example.myapplication.ui.components.SearchBar
import com.example.myapplication.ui.events.component.EventPoster
import com.example.myapplication.ui.theme.CalendarCardBlue
import com.example.myapplication.ui.theme.DarkYellow
import com.example.myapplication.ui.theme.Green
import com.example.myapplication.ui.theme.Orange
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.PageTitleStyle
import com.example.myapplication.ui.theme.Red
import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.TagStyle
import com.example.myapplication.ui.theme.White
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One card of the history: what happened and the event it happened at.
 *
 * @property entry The status.
 * @property event The event, or null if it could not be loaded.
 * @property club The event's club, or null if it could not be loaded.
 */
data class HistoryCard(val entry: HistoryEntry, val event: Event?, val club: Club?)

/**
 * The history as it looks, with no Firebase.
 *
 * @param cards The events, newest first.
 * @param posters Each event's first poster by the event id.
 * @param loading True while the history is being loaded.
 * @param modifier Layout changes from the caller.
 */
@Composable
fun AttendanceHistoryContent(
    cards: List<HistoryCard>,
    posters: Map<String, PosterUpload>,
    loading: Boolean,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    // The failed event whose reason is showing
    var opened by remember { mutableStateOf<String?>(null) }
    val shown = Filter.search(cards, query) { card -> listOf(card.event?.title ?: "") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(White)
    ) {
        Header()
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Text("Attendance", style = PageTitleStyle, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            SearchBar(
                query = query,
                onQueryChange = { text -> query = text },
                hint = "Search by Event Title",
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))

            if (shown.isEmpty()) {
                var emptyText = if (loading) "Loading…" else "No attendance yet"
                if (query.trim().isNotEmpty()) {
                    emptyText = "No event matches your search"
                }
                Text(emptyText, style = HintStyle, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(shown, key = { card -> card.entry.eventId }) { card ->
                        val failed = card.entry.status == HistoryStatus.FAILED || card.entry.status == HistoryStatus.INCOMPLETE
                        HistoryRow(
                            card = card,
                            poster = posters[card.entry.eventId],
                            showReason = failed && opened == card.entry.eventId,
                            onClick = {
                                if (failed) {
                                    opened = if (opened == card.entry.eventId) null else card.entry.eventId
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

// The poster, then the title, club and Scpd, with the status on the right
@Composable
private fun HistoryRow(card: HistoryCard, poster: PosterUpload?, showReason: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val title = card.event?.title ?: "Event"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CalendarCardBlue)
            .border(BorderStroke(1.dp, Navy), shape)
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EventPoster(
                title = title,
                poster = poster,
                modifier = Modifier.size(width = 52.dp, height = 68.dp),
                titlePadding = 2.dp
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = SmallTitleStyle)
                val club = card.club
                if (club != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ClubLogo(club = club, size = 18)
                        Spacer(Modifier.width(6.dp))
                        Text(club.name, style = TagStyle)
                    }
                }
                val event = card.event
                if (event != null) {
                    Text("Scpd: " + event.pointsRequested, style = TagStyle)
                }
            }
            val (word, colour) = statusLook(card.entry.status)
            Text(word, style = SmallTitleStyle, color = colour)
        }
        if (showReason) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), thickness = 2.dp, color = LightBlue)
            Text("Reason for failure: " + card.entry.reason, style = TagStyle)
        }
    }
}

private fun statusLook(status: HistoryStatus): Pair<String, Color> {
    return when (status) {
        HistoryStatus.PENDING -> "Pending" to DarkYellow
        HistoryStatus.SUCCESS -> "Success" to Green
        HistoryStatus.INCOMPLETE -> "Incomplete" to Orange
        HistoryStatus.FAILED -> "Failed" to Red
    }
}

/**
 * Loads the user's history from the server and the scans on this phone. Without signal the waiting and refused scans
 * still show.
 *
 * @param onBack Called when the phone's back button is used.
 * @param modifier Layout changes from the caller.
 */
@Composable
fun AttendanceHistoryPage(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val preview = LocalInspectionMode.current
    var cards by remember { mutableStateOf<List<HistoryCard>>(emptyList()) }
    var posters by remember { mutableStateOf<Map<String, PosterUpload>>(emptyMap()) }
    var loading by remember { mutableStateOf(!preview) }

    BackHandler { onBack() }

    LaunchedEffect(Unit) {
        if (preview) {
            return@LaunchedEffect
        }
        val uid = AuthManager.currentUserId()
        val scans = ScanQueue.load(uid ?: ScanQueue.SIGNED_OUT)
        val participations = if (uid == null) {
            emptyList()
        } else {
            loadOr(emptyList()) { ParticipantsManager.getSignUps(uid) }
        }
        val ids = (participations.map { it.eventId } + scans.map { it.record.eventId }).distinct()
        val saved = if (uid == null) emptyList() else OfflineCache.load(uid, null)?.events ?: emptyList()
        val events = (saved + loadOr(emptyList()) { EventManager.getEventsByIds(ids) }).associateBy { it.id }
        val clubs = loadOr(emptyMap()) { ClubManager.getAllClubs() }

        cards = AttendanceHistory
            .entries(
                participations, scans, events.mapValues { it.value.endTime }, System.currentTimeMillis(),
                events.mapValues { it.value.minimumMinutes }
            )
            .map { entry -> HistoryCard(entry, events[entry.eventId], clubs[events[entry.eventId]?.clubId]) }
        loading = false

        for (card in cards) {
            val id = card.entry.eventId
            val poster = loadOr(null) { EventManager.getFirstPoster(id) }
            if (poster != null) {
                posters = posters + (id to poster)
            }
        }
    }

    AttendanceHistoryContent(cards = cards, posters = posters, loading = loading, modifier = modifier)
}

// A server read that gives the fallback when it fails or takes too long, as it does without signal
private suspend fun <T> loadOr(fallback: T, load: suspend () -> T): T {
    return try {
        withTimeoutOrNull(5000) { load() } ?: fallback
    } catch (e: Exception) {
        print("Error: $e")
        fallback
    }
}

@Preview(name = "Attendance history", showBackground = true, heightDp = 700)
@Composable
fun AttendanceHistoryPreview() {
    val club = Club(id = "music", name = "Music Society")
    fun card(id: String, title: String, status: HistoryStatus) = HistoryCard(
        HistoryEntry(id, status, if (status == HistoryStatus.FAILED) "No check out was recorded" else null, 0L),
        Event(id = id, title = title, clubId = club.id, pointsRequested = 2),
        club
    )
    MyApplicationTheme {
        AttendanceHistoryContent(
            cards = listOf(
                card("1", "Music Festival", HistoryStatus.PENDING),
                card("2", "Seismic Wave", HistoryStatus.FAILED),
                card("3", "Mystic Rock", HistoryStatus.SUCCESS)
            ),
            posters = emptyMap(),
            loading = false
        )
    }
}
