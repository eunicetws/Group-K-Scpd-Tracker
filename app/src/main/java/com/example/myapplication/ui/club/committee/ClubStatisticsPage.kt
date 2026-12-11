/*
 * Committee: the club's statistics by month or year, with the pie chart pieces also used by EventStatisticsPage.
 * Used by mainApp for the committee Statistics page.
 */
package com.example.myapplication.ui.club.committee

import android.annotation.SuppressLint
import com.example.myapplication.clubs.Membership
import com.example.myapplication.clubs.ClubStatistics
import com.example.myapplication.clubs.properties.EventStat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.Participants
import com.example.myapplication.clubs.MembershipManager
import com.example.myapplication.clubs.MembershipRole
import com.example.myapplication.events.ParticipationManager
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.components.Header
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.LabelStyle
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.White
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import com.example.myapplication.ui.theme.PieChartColors


/**
 * The Club Statistic page. It shows the club's numbers for a month, with arrows to change the month, the
 * numbers for that month's year, and the participants across the year's events.
 *
 * @param stats Every event of the club that has ended, with its sign-ups.
 * @param modifier Modifier for the page's layout.
 * @param message Error to show, or null for none.
 * @param startYear The year to start on.
 * @param startMonth The month to start on, 1 for January to 12 for December.
 */
@SuppressLint("AutoboxingStateCreation")
@Composable
fun ClubStatisticsPage(
    stats: List<EventStat>,
    modifier: Modifier = Modifier,
    message: String? = null,
    startYear: Int = Calendar.getInstance().get(Calendar.YEAR),
    startMonth: Int = Calendar.getInstance().get(Calendar.MONTH) + 1
) {
    var year by remember { mutableIntStateOf(startYear) }
    var month by remember { mutableIntStateOf(startMonth) }

    val monthStats = ClubStatistics.inMonth(stats, year, month)
    val yearStats = ClubStatistics.inYear(stats, year)
    val monthSummary = ClubStatistics.summarize(monthStats)
    val yearSummary = ClubStatistics.summarize(yearStats)

    val monthLabel = monthName(year, month)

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Club Statistic", style = SectionTitleStyle)
            Spacer(Modifier.height(8.dp))
            StatRow("Total events", stats.size.toString())

            if (message != null) {
                Spacer(Modifier.height(8.dp))
                Text(message, style = ErrorStyle)
            }

            Divider()

            // The month, with arrows to change it
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "<",
                    style = SectionTitleStyle,
                    modifier = Modifier
                        .clickable {
                            if (month == 1) {
                                month = 12
                                year -= 1
                            } else {
                                month -= 1
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
                // The title takes the space between the arrows, so it stays centred whatever the month is
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Across Events per Month",
                        style = SmallTitleStyle,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        monthLabel,
                        style = BodyStyle,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    ">",
                    style = SectionTitleStyle,
                    modifier = Modifier
                        .clickable {
                            if (month == 12) {
                                month = 1
                                year += 1
                            } else {
                                month += 1
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            StatRow("Total Events", monthSummary.totalEvents.toString())
            StatRow("Average number of participants", ClubStatistics.formatAverage(monthSummary.averageParticipants))
            StatRow("% members joined", monthSummary.memberPercent.toString() + "%")
            StatRow("% non-members joined", monthSummary.nonMemberPercent.toString() + "%")
            Spacer(Modifier.height(12.dp))
            Text("Participants in each event type", style = LabelStyle)
            Spacer(Modifier.height(8.dp))
            PieChart(ClubStatistics.participantsByActivityType(monthStats))
            Spacer(Modifier.height(12.dp))
            StatRow("Best performance", eventTitle(monthSummary.best))
            StatRow("Worst performance", eventTitle(monthSummary.worst))

            Divider()

            // The year
            Text("Across Events per Year: $year", style = SmallTitleStyle)
            Spacer(Modifier.height(8.dp))
            StatRow("Average number of participants", ClubStatistics.formatAverage(yearSummary.averageParticipants))
            StatRow("Target Participants", ClubStatistics.formatAverage(yearSummary.averageTarget))
            StatRow("% members joined", yearSummary.memberPercent.toString() + "%")
            StatRow("% non-members joined", yearSummary.nonMemberPercent.toString() + "%")
            Spacer(Modifier.height(12.dp))
            Text("Participants in each event type", style = LabelStyle)
            Spacer(Modifier.height(8.dp))
            PieChart(ClubStatistics.participantsByActivityType(yearStats))
            Spacer(Modifier.height(12.dp))
            StatRow("Best performance", eventTitle(yearSummary.best))
            StatRow("Worst performance", eventTitle(yearSummary.worst))

            Divider()

            // Participants across the year's events
            Text("Participants Across Events", style = SmallTitleStyle)
            Spacer(Modifier.height(8.dp))
            BarChart(yearStats)
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * Writes a month and year as text.
 *
 * @param year The year.
 * @param month The month, 1 for January to 12 for December.
 * @return The month and year, for example December 2026.
 */
private fun monthName(year: Int, month: Int): String {
    val calendar = Calendar.getInstance()
    calendar.set(year, month - 1, 1)
    return SimpleDateFormat("MMMM yyyy", Locale.US).format(calendar.time)
}

/**
 * Gets the title to show for the best or worst event.
 *
 * @param stat The event, or null if there is none.
 * @return The title of the event, or a dash if there is no event.
 */
private fun eventTitle(stat: EventStat?): String {
    if (stat == null) {
        return "-"
    }
    return stat.event.title
}

/**
 * A light blue line between the sections of the statistics pages. Also used by EventStatisticsPage.
 */
@Composable
internal fun Divider() {
    HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), thickness = 2.dp, color = LightBlue)
}

/**
 * One line of the statistics pages, the label on the left and its number on the right.
 * Also used by EventStatisticsPage.
 *
 * @param label The label.
 * @param value The number, as text.
 */
@Composable
internal fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = BodyStyle, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(value, style = SmallTitleStyle, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * A pie with a key under it. Says so when there is nothing to show. Also used by EventStatisticsPage.
 *
 * @param values Each slice's name, for example an activity type, and its number.
 */
@Composable
internal fun PieChart(values: Map<String, Int>) {
    var total = 0
    for (value in values.values) {
        total += value
    }
    if (total == 0) {
        Text("No participants yet", style = HintStyle)
    } else {
        Canvas(modifier = Modifier.size(150.dp)) {
            var startAngle = -90f
            var index = 0
            for (type in values.keys) {
                val value = values[type]
                if (value != null) {
                    val sweep = value * 360f / total
                    drawArc(
                        color = PieChartColors[index % PieChartColors.size],
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = true
                    )
                    startAngle += sweep
                    index += 1
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        var keyIndex = 0
        for (type in values.keys) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(PieChartColors[keyIndex % PieChartColors.size])
                )
                Spacer(Modifier.width(6.dp))
                Text(type + " (" + values[type] + ")", style = HintStyle)
            }
            keyIndex += 1
        }
    }
}

/**
 * Bars going across, one for each event, as long as its number of participants compared with the biggest.
 *
 * @param stats The events to show, one bar each.
 */
@Composable
private fun BarChart(stats: List<EventStat>) {
    if (stats.isEmpty()) {
        Text("No events yet", style = HintStyle)
    } else {
        var biggest = 1
        for ((_, participants) in stats) {
            if (participants > biggest) {
                biggest = participants
            }
        }

        for ((event, participants) in stats) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    event.title,
                    style = HintStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(0.4f)
                )
                Spacer(Modifier.width(6.dp))
                Box(modifier = Modifier.weight(0.6f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(participants.toFloat() / biggest)
                            .height(14.dp)
                            .background(Navy)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(participants.toString(), style = HintStyle)
            }
        }
    }
}

/**
 * Loads the club's events, who signed up for them and who belongs to the club, and shows the statistics.
 *
 * @param clubId The club the committee member is acting for, or null if none is picked.
 * @param modifier Modifier for the page's layout.
 */
@Composable
fun ClubStatisticsPageFirebase(clubId: String?, modifier: Modifier = Modifier) {
    val inPreviewPane = LocalInspectionMode.current
    var stats by remember { mutableStateOf<List<EventStat>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(clubId) {
        if (inPreviewPane) {
            loading = false
            return@LaunchedEffect
        }
        if (clubId == null) {
            message = "No club selected"
            loading = false
            return@LaunchedEffect
        }

        // Load the club's events and their participants, an error is shown and the numbers that did load are kept
        var events = listOf<Event>()
        var participants = listOf<Participants>()
        var loadError: String? = null
        try {
            events = EventManager.getClubEvents(clubId)
            val eventIds = mutableListOf<String>()
            for ((id, _, _, _, _, _, _, _, _, _, _, _, _, _, _, status) in events) {
                if (status == EventStatus.APPROVED) {
                    eventIds.add(id)
                }
            }
            participants = ParticipationManager.getEventParticipants(eventIds)
        } catch (e: Exception) {
            print("Error: $e")
            loadError = e.message
        }

        var memberships = emptyList<Membership>()
        var membersError: String? = null
        try {
            memberships = MembershipManager.getClubMembers(clubId)
        } catch (e: Exception) {
            print("Error: $e")
            membersError = e.message
        }

        // Everyone with a MEMBER or COMMITTEE row in the memberships of this club belongs to the club
        val memberUids = mutableSetOf<String>()
        for ((uid, _, role) in memberships) {
            if (role == MembershipRole.MEMBER || role == MembershipRole.COMMITTEE) {
                memberUids.add(uid)
            }
        }
        stats = ClubStatistics.buildEventStats(events, participants, memberUids, System.currentTimeMillis())

        // Show the first error
        message = loadError ?: membersError
        loading = false
    }

    Box(modifier.fillMaxSize()) {
        ClubStatisticsPage(stats = stats, message = message)
        DelayedLoading(isLoading = loading)
    }
}

/**
 * Made up events for the previews, not real data.
 *
 * @return The sample events.
 */
private fun sampleStats(): List<EventStat> {
    val calendar = Calendar.getInstance()
    val now = calendar.timeInMillis
    val day = 24 * 60 * 60 * 1000L
    return listOf(
        EventStat(
            Event(id = "1", title = "Music Festival", activityType = "Festive", targetParticipants = 60,
                startTime = now - 2 * day, endTime = now - day, status = EventStatus.APPROVED),
            participants = 55, memberParticipants = 30
        ),
        EventStat(
            Event(id = "2", title = "Theory of Music", activityType = "Talk", targetParticipants = 40,
                startTime = now - 4 * day, endTime = now - 3 * day, status = EventStatus.APPROVED),
            participants = 12, memberParticipants = 10
        )
    )
}

@Preview(name = "Statistics", showBackground = true, heightDp = 1800)
@Composable
fun ClubStatisticsPagePreview() {
    MyApplicationTheme {
        ClubStatisticsPage(stats = sampleStats())
    }
}

@Preview(name = "Statistics - empty", showBackground = true, heightDp = 1200)
@Composable
fun ClubStatisticsPageEmptyPreview() {
    MyApplicationTheme {
        ClubStatisticsPage(stats = emptyList())
    }
}
