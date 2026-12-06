package com.example.myapplication.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.events.Event
import com.example.myapplication.events.EventSession
import com.example.myapplication.events.EventStatus
import com.example.myapplication.ui.components.Header
import com.example.myapplication.ui.theme.Navy
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val WEEKDAY_LETTERS = listOf("S", "M", "T", "W", "T", "F", "S")   // Sunday first, like the design
private val CELL_COLOR = Color(0xFFC8D9EE)
private val CARD_COLOR = Color(0xFFE9F1FB)

// Event strips are coloured per club, so one club's events always look alike
private val EVENT_COLORS = listOf(
    Color(0xFFCDA4FF), // purple
    Color(0xFF9EEBD9), // green
    Color(0xFFFFD08A), // orange
    Color(0xFFA9C7FF)  // blue
)

private fun eventColor(event: Event): Color =
    EVENT_COLORS[(event.clubId.hashCode() and Int.MAX_VALUE) % EVENT_COLORS.size]

// Helpers
// One event can have several dates (sessions). Older events have none, so fall back
// to the event's own start and end time.
private fun Event.dateRanges(): List<EventSession> =
    sessions.ifEmpty { listOf(EventSession(startTime, endTime)) }

// A day as one number, e.g. 25 Nov 2026 -> 20261125. Easy to compare and use as a map key.
private fun dayKey(cal: Calendar): Int =
    cal.get(Calendar.YEAR) * 10000 + (cal.get(Calendar.MONTH) + 1) * 100 + cal.get(Calendar.DAY_OF_MONTH)

private data class DayEntry(val event: Event, val session: EventSession)

// Works out which events fall on which days. A session that runs over several days
// shows up on every one of them.
private fun groupByDay(events: List<Event>): Map<Int, List<DayEntry>> {
    val result = mutableMapOf<Int, MutableList<DayEntry>>()
    for (event in events) {
        for (session in event.dateRanges()) {
            val cal = Calendar.getInstance()
            cal.timeInMillis = session.startTime
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            var guard = 0
            while (cal.timeInMillis < session.endTime && guard < 31) {
                result.getOrPut(dayKey(cal)) { mutableListOf() }.add(DayEntry(event, session))
                cal.add(Calendar.DAY_OF_MONTH, 1)
                guard++
            }
        }
    }
    return result.mapValues { (_, list) -> list.sortedBy { it.session.startTime } }
}

// Screen (stateless: you pass in the events to show)
// Later this will receive the student's BOOKED events.
// `poster` draws the picture on the event card; swap in your groupmate's PosterImage later.
@Composable
fun CalendarPage(
    events: List<Event>,
    modifier: Modifier = Modifier,
    poster: @Composable (Event) -> Unit = { PosterPlaceholder(it) }
) {
    val today = remember { Calendar.getInstance() }
    var year by remember { mutableIntStateOf(today.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(today.get(Calendar.MONTH)) }   // 0 = January
    var selected by remember { mutableStateOf<DayEntry?>(null) }

    val eventsByDay = remember(events) { groupByDay(events) }
    val todayKey = dayKey(today)

    val monthNames = remember { DateFormatSymbols.getInstance().months.take(12) }
    val years = remember { (today.get(Calendar.YEAR) - 1..today.get(Calendar.YEAR) + 1).toList() }

    // Layout numbers for the month being shown
    val firstOfMonth = Calendar.getInstance().apply { clear(); set(year, month, 1) }
    val offset = firstOfMonth.get(Calendar.DAY_OF_WEEK) - 1   // Sunday = 0 ... Saturday = 6
    val daysInMonth = firstOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
    val rows = (offset + daysInMonth + 6) / 7

    Column(modifier.fillMaxSize().background(Color.White)) {
        Header()

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 16.dp)
        ) {
            // Month and year pickers
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PillDropdown(
                    text = monthNames[month],
                    options = monthNames,
                    onPick = { index -> month = index; selected = null },
                    modifier = Modifier.weight(1.6f)
                )
                PillDropdown(
                    text = year.toString(),
                    options = years.map { it.toString() },
                    onPick = { index -> year = years[index]; selected = null },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(16.dp))

            // weekdays
            Row(Modifier.fillMaxWidth()) {
                for (letter in WEEKDAY_LETTERS) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier.size(30.dp).clip(CircleShape).background(CELL_COLOR),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(letter, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // The month grid
            for (row in 0 until rows) {
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    for (col in 0 until 7) {
                        val day = row * 7 + col - offset + 1
                        if (day !in 1..daysInMonth) {
                            Spacer(Modifier.weight(1f).padding(2.dp))
                        } else {
                            val key = year * 10000 + (month + 1) * 100 + day
                            val entries = eventsByDay[key].orEmpty()
                            DayCell(
                                day = day,
                                entries = entries,
                                isToday = key == todayKey,
                                onDayClick = { selected = entries.firstOrNull() },
                                onEntryClick = { entry -> selected = entry },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Details of the tapped event
            val shown = selected
            if (shown != null) {
                Spacer(Modifier.height(12.dp))
                EventDetailCard(shown, poster)
            }
            Spacer(Modifier.height(16.dp))
        }
        // The bottom bar comes from MainApp
    }
}

// Pieces
@Composable
private fun PillDropdown(
    text: String,
    options: List<String>,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(4.dp, RoundedCornerShape(50))
                .clip(RoundedCornerShape(50))
                .background(CELL_COLOR)
                .clickable { expanded = true }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Choose")
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = CELL_COLOR,
            modifier = Modifier.heightIn(max = 280.dp)
        ) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = { Text(option, fontWeight = FontWeight.Bold) },
                    onClick = {
                        onPick(index)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun DayCell(
    day: Int,
    entries: List<DayEntry>,
    isToday: Boolean,
    onDayClick: () -> Unit,
    onEntryClick: (DayEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    var cellModifier = modifier
        .padding(2.dp)
        .height(84.dp)
        .clip(shape)
        .background(CELL_COLOR)
    if (isToday) {
        cellModifier = cellModifier.border(1.5.dp, Navy, shape)
    }

    Column(
        modifier = cellModifier.clickable(onClick = onDayClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            day.toString(),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
        )
        // Show up to two events as coloured strips, with the title cut-off like the design
        for (entry in entries.take(2)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
                    .background(eventColor(entry.event))
                    .clickable { onEntryClick(entry) }
                    .padding(horizontal = 2.dp, vertical = 1.dp)
            ) {
                Text(
                    entry.event.title,
                    fontSize = 8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    color = Color.Black
                )
            }
        }
        if (entries.size > 2) {
            Text("+${entries.size - 2}", fontSize = 9.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun EventDetailCard(entry: DayEntry, poster: @Composable (Event) -> Unit) {
    val event = entry.event
    val session = entry.session
    val shape = RoundedCornerShape(20.dp)

    val dayFormat = SimpleDateFormat("d MMMM", Locale.getDefault())
    val shortDayFormat = SimpleDateFormat("d MMM", Locale.getDefault())
    val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    val startCal = Calendar.getInstance().apply { timeInMillis = session.startTime }
    val endCal = Calendar.getInstance().apply { timeInMillis = session.endTime }
    val dateText = if (dayKey(startCal) == dayKey(endCal)) {
        dayFormat.format(session.startTime)
    } else {
        "${shortDayFormat.format(session.startTime)} - ${shortDayFormat.format(session.endTime)}"
    }
    val timeText = "${timeFormat.format(session.startTime)} - ${timeFormat.format(session.endTime)}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CARD_COLOR)
            .border(2.dp, Navy, shape)
            .padding(12.dp)
    ) {
        Box(Modifier.size(width = 120.dp, height = 165.dp).clip(RoundedCornerShape(6.dp))) {
            poster(event)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(event.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp)
            Spacer(Modifier.height(8.dp))
            InfoRow(Icons.Default.DateRange, "Date: $dateText")
            InfoRow(Icons.Default.AccessTime, "Time: $timeText")
            if (event.venue.isNotBlank()) {
                InfoRow(Icons.Default.LocationOn, "Venue: ${event.venue}")
            }
        }
    }
}

@Composable
private fun InfoRow(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 14.sp)
    }
}

// Shown until real posters are hooked up
@Composable
private fun PosterPlaceholder(event: Event) {
    Box(
        modifier = Modifier.fillMaxSize().background(Navy).padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(event.title, color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

// ---------------------------------------------------------------
// Preview with fake events in the current month
// ---------------------------------------------------------------

private fun thisMonth(day: Int, hour: Int, minute: Int = 0): Long =
    Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
    }.timeInMillis

@Preview(showBackground = true, heightDp = 900)
@Composable
fun CalendarPagePreview() {
    val events = listOf(
        Event(
            id = "1", clubId = "club1", title = "Professional Development", venue = "UG Room",
            startTime = thisMonth(17, 9), endTime = thisMonth(17, 12), status = EventStatus.APPROVED
        ),
        Event(
            id = "2", clubId = "club2", title = "Literature Review", venue = "Library",
            startTime = thisMonth(17, 14), endTime = thisMonth(17, 16), status = EventStatus.APPROVED
        ),
        Event(
            id = "3", clubId = "club1", title = "Conspiracies Cancer Forum", venue = "UG Room",
            startTime = thisMonth(28, 11), endTime = thisMonth(28, 16, 30), status = EventStatus.APPROVED
        )
    )
    CalendarPage(events)
}