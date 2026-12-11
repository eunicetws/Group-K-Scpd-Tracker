/*
 * Committee: an approved event's statistics (views, sign-ups, attendance and who signed up).
 * Used by ApprovedEventPages for the Statistics tab.
 */
package com.example.myapplication.ui.events.club

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.ParticipationManager
import com.example.myapplication.events.EventStatistics
import com.example.myapplication.events.properties.EventStats
import com.example.myapplication.ui.club.committee.Divider
import com.example.myapplication.ui.club.committee.PieChart
import com.example.myapplication.ui.club.committee.StatRow
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.components.HeaderBack
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.PageTitleStyle
import com.example.myapplication.ui.theme.LabelStyle
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.White

/**
 * The Event Statistics page of an approved event: its views, then the numbers for its sign-ups, for its
 * participants, and for when they checked in and out.
 *
 * @param eventTitle The event's title, shown at the top.
 * @param views How many times students opened the event.
 * @param stats The event's sign-up and attendance numbers.
 * @param modifier Layout changes from the caller.
 * @param message Error to show.
 * @param onBack Called when Back is tapped.
 */
@Composable
fun EventStatisticsPage(
    eventTitle: String,
    views: Int,
    stats: EventStats,
    modifier: Modifier = Modifier,
    message: String? = null,
    onBack: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(White)
    ) {
        HeaderBack(onBackClick = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(eventTitle, style = PageTitleStyle, textAlign = TextAlign.Center)
            Divider()
            StatRow("Views", views.toString())

            val shownMessage = message
            if (shownMessage != null) {
                Spacer(Modifier.height(8.dp))
                Text(shownMessage, style = ErrorStyle)
            }

            Divider()

            // Sign-ups
            Text("Sign Ups", style = SectionTitleStyle)
            Spacer(Modifier.height(8.dp))
            StatRow("Number of Sign Ups", stats.signUps.toString())
            StatRow("% of members signed up", stats.memberSignUpPercent.toString() + "%")
            StatRow("% of non-members signed up", stats.nonMemberSignUpPercent.toString() + "%")
            Spacer(Modifier.height(12.dp))
            Text("Sign ups' courses", style = LabelStyle)
            Spacer(Modifier.height(8.dp))
            PieChart(stats.signUpsByCourse)

            Divider()

            // Participants
            Text("Participants", style = SectionTitleStyle)
            Spacer(Modifier.height(8.dp))
            StatRow("Number of Participants", stats.participants.toString())
            StatRow("Target Participants", stats.targetParticipants.toString())
            StatRow("% of members joined", stats.memberParticipantPercent.toString() + "%")
            StatRow("% of non-members joined", stats.nonMemberParticipantPercent.toString() + "%")
            Spacer(Modifier.height(12.dp))
            Text("Participants' courses", style = LabelStyle)
            Spacer(Modifier.height(8.dp))
            PieChart(stats.participantsByCourse)
            Spacer(Modifier.height(12.dp))
            StatRow("% of Sign Ups Participated", stats.signUpsParticipatedPercent.toString() + "%")
            StatRow("% of Actual Participants over Target Participants", stats.targetReachedPercent.toString() + "%")

            Divider()

            // Check in and out
            Text("Check In & Out", style = SectionTitleStyle)
            Spacer(Modifier.height(8.dp))
            StatRow("Average Check-in Time", stats.averageCheckIn)
            StatRow("Average Check-out Time", stats.averageCheckOut)
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * Loads the people of the event, from the participations collection with their users and the club's
 * memberships, and shows the event's statistics.
 *
 * @param event The event shown.
 * @param modifier Layout changes from the caller.
 * @param onBack Called when Back is tapped.
 */
@Composable
fun EventStatisticsPageFirebase(event: Event, modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val inPreviewPane = LocalInspectionMode.current
    var stats by remember { mutableStateOf(EventStatistics.summarize(emptyList(), event.targetParticipants)) }
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(event.id) {
        if (inPreviewPane) {
            loading = false
            return@LaunchedEffect
        }
        try {
            val people = ParticipationManager.loadParticipants(event.id, event.clubId)
            stats = EventStatistics.summarize(people, event.targetParticipants)
            message = null
        } catch (e: Exception) {
            print("Error: $e")
            message = e.message
        }
        loading = false
    }

    Box(modifier.fillMaxSize()) {
        EventStatisticsPage(
            eventTitle = event.title,
            views = event.views,
            stats = stats,
            message = message,
            onBack = onBack
        )
        DelayedLoading(isLoading = loading)
    }
}

@Preview(name = "Event statistics", showBackground = true, heightDp = 1500)
@Composable
fun EventStatisticsPagePreview() {
    MyApplicationTheme {
        EventStatisticsPage(
            eventTitle = "Music Festival",
            views = 25,
            stats = EventStats(
                signUps = 20,
                memberSignUpPercent = 2,
                nonMemberSignUpPercent = 98,
                signUpsByCourse = linkedMapOf("Other" to 8, "Computer Science" to 5, "Mathematics" to 4, "Business Management" to 3),
                participants = 20,
                targetParticipants = 20,
                memberParticipantPercent = 2,
                nonMemberParticipantPercent = 98,
                participantsByCourse = linkedMapOf("Other" to 8, "Computer Science" to 5, "Mathematics" to 4, "Business Management" to 3),
                signUpsParticipatedPercent = 17,
                targetReachedPercent = 100,
                averageCheckIn = "20:10",
                averageCheckOut = "20:40"
            )
        )
    }
}
