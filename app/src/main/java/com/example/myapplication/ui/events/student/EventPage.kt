/*
 * Student: a simple searchable list of events as cards.
 * Only used by EventsTestActivity for trying things out.
 */
package com.example.myapplication.ui.events.student

import com.example.myapplication.Filter
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.SectionTitleStyle

// Takes its data as a parameter, so a preview can feed it fake events.
@Composable
fun EventsPage(events: List<Event>, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    val shown = Filter.search(events, query) { event -> listOf(event.title, event.venue, event.description) }

    Column(modifier.padding(16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search events") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        if (shown.isEmpty()) {
            Text("No events found")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shown, key = { it.id }) { EventCard(it) }
            }
        }
    }
}

// One event as a card: title, venue, Scpd, sign-ups and whether it is full
@Composable
private fun EventCard(event: Event) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(event.title, style = SectionTitleStyle)
            Text(event.venue)
            Text("${event.pointsRequested} points · ${event.bookedCount}/${event.capacity} booked")
            Text(if (EventRules.isFull(event)) "Full" else event.status.name)
        }
    }
}

private val sampleEvents = listOf(
    Event(
        id = "1", clubId = "club1", title = "Chess Night", venue = "Hall A",
        pointsRequested = 3, capacity = 40, bookedCount = 12, status = EventStatus.APPROVED
    ),
    Event(
        id = "2", clubId = "club1", title = "Hackathon", venue = "Lab 3",
        pointsRequested = 5, capacity = 50, bookedCount = 50, status = EventStatus.APPROVED
    )
)

/**
 * Loads the approved events from Firestore and shows them in EventsPage, with an error if they can't be loaded.
 *
 * @param modifier Layout changes from the caller.
 */
@Composable
fun EventsPageFirebase(modifier: Modifier = Modifier) {
    val inPreviewPane = LocalInspectionMode.current
    var events by remember { mutableStateOf<List<Event>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (!inPreviewPane) {
            try {
                events = EventManager.getApprovedEvents()
                error = null
            } catch (e: Exception) {
                print("Error: $e")
                error = e.message
            }
        }
    }

    Column(modifier) {
        if (error != null) {
            Text(
                "Could not load events: $error",
                style = ErrorStyle,
                modifier = Modifier.padding(16.dp)
            )
        }
        EventsPage(events)
    }
}

@Preview(showSystemUi = true)
@Composable
fun EventsPagePreview() {
    MyApplicationTheme { EventsPageFirebase() }
}

@Preview(showSystemUi = true)
@Composable
fun EventsPageSamplePreview() {
    MyApplicationTheme { EventsPage(sampleEvents) }
}

@Preview(showSystemUi = true)
@Composable
fun EventsPageEmptyPreview() {
    MyApplicationTheme { EventsPage(emptyList()) }
}