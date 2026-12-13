/*
 * The calendar: a month grid with the events on their days, and the details of a tapped event.
 * Used by mainApp for the student and committee Calendar tabs.
 */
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
import com.example.myapplication.calendar.CalendarRules
import com.example.myapplication.calendar.DayEntry
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.ui.components.Header
import com.example.myapplication.ui.events.component.PosterImage
import com.example.myapplication.ui.theme.Navy
import java.text.DateFormatSymbols
import java.util.Calendar
import com.example.myapplication.ui.theme.CalendarCellBlue
import com.example.myapplication.ui.theme.CalendarCardBlue
import com.example.myapplication.ui.theme.CalendarEventColors
import com.example.myapplication.ui.theme.White
import com.example.myapplication.ui.theme.Black

private val WEEKDAY_LETTERS = listOf("S", "M", "T", "W", "T", "F", "S")   // Sunday first, like the design

/**
 * Picks the colour of an event's strip, one colour for each club.
 *
 * @param event The event.
 * @return The colour.
 */
private fun eventColor(event: Event): Color =
    CalendarEventColors[CalendarRules.colorIndex(event.clubId, CalendarEventColors.size)]

/**
 * The calendar page, with month and year pickers, the month grid and the details of the tapped event.
 *
 * @param events The events to show.
 * @param modifier Layout changes from the caller.
 * @param posters Each event's first poster by the event id. Missing or null shows a placeholder.
 * @param onEventSelected Called with a tapped event, so the caller can load its poster.
 */
@Composable
fun CalendarPage(
    events: List<Event>,
    modifier: Modifier = Modifier,
    posters: Map<String, PosterUpload?> = emptyMap(),
    onEventSelected: (Event) -> Unit = {}
) {
    val today = remember { Calendar.getInstance() }
    var year by remember { mutableIntStateOf(today.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(today.get(Calendar.MONTH)) }   // 0 = January
    var selected by remember { mutableStateOf<DayEntry?>(null) }

    // Ask for the poster whenever a different event is tapped
    LaunchedEffect(selected) {
        selected?.let { onEventSelected(it.event) }
    }

    val eventsByDay = remember(events) { CalendarRules.groupByDay(events) }
    val todayKey = CalendarRules.dayKey(today)

    val monthNames = remember { DateFormatSymbols.getInstance().months.take(12) }
    val years = remember { (today.get(Calendar.YEAR)..today.get(Calendar.YEAR) + 2).toList() }

    // Layout numbers for the month being shown
    val offset = CalendarRules.firstDayOffset(year, month)
    val daysInMonth = CalendarRules.daysInMonth(year, month)
    val rows = CalendarRules.weekRows(offset, daysInMonth)

    Column(modifier.fillMaxSize().background(White)) {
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
                            modifier = Modifier.size(30.dp).clip(CircleShape).background(CalendarCellBlue),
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
                    for (column in 0 until 7) {
                        val day = row * 7 + column - offset + 1
                        if (day !in 1..daysInMonth) {
                            Spacer(Modifier.weight(1f).padding(2.dp))
                        } else {
                            val key = CalendarRules.dayKey(year, month, day)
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
                EventDetailCard(shown, posters[shown.event.id])
            }
            Spacer(Modifier.height(16.dp))
        }
        // The bottom bar comes from MainApp
    }
}

/**
 * A pill shaped dropdown, for the month and the year.
 *
 * @param text The option that is selected.
 * @param options The options to choose from.
 * @param onPick Called with the position of the chosen option.
 * @param modifier Layout changes from the caller.
 */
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
                .background(CalendarCellBlue)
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
            containerColor = CalendarCellBlue,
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

/**
 * One day of the month grid, with up to two events as coloured strips and a count of the rest.
 *
 * @param day The day of the month.
 * @param entries The events on the day.
 * @param isToday True to draw a border round today.
 * @param onDayClick Called when the day is tapped.
 * @param onEntryClick Called when an event's strip is tapped.
 * @param modifier Layout changes from the caller.
 */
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
        .background(CalendarCellBlue)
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
                    color = Black
                )
            }
        }
        if (entries.size > 2) {
            Text("+${entries.size - 2}", fontSize = 9.sp, textAlign = TextAlign.Center)
        }
    }
}

/**
 * The details of the tapped event: its poster, title, date, time and venue.
 *
 * @param entry The event and the date that was tapped.
 * @param poster The event's first poster, or null to show a placeholder.
 */
@Composable
private fun EventDetailCard(entry: DayEntry, poster: PosterUpload?) {
    val event = entry.event
    val session = entry.session
    val shape = RoundedCornerShape(20.dp)

    val dateText = CalendarRules.dateText(session)
    val timeText = CalendarRules.timeText(session)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CalendarCardBlue)
            .border(2.dp, Navy, shape)
            .padding(12.dp)
    ) {
        Box(Modifier.size(width = 120.dp, height = 165.dp).clip(RoundedCornerShape(6.dp))) {
            if (poster != null) {
                PosterImage(poster = poster, modifier = Modifier.fillMaxSize())
            } else {
                PosterPlaceholder(event)
            }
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

/**
 * One line of the details with its icon.
 *
 * @param icon The icon.
 * @param text The line.
 */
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

/**
 * Shown while the poster loads, or when an event has no poster.
 *
 * @param event The event, its title is written on it.
 */
@Composable
private fun PosterPlaceholder(event: Event) {
    Box(
        modifier = Modifier.fillMaxSize().background(Navy).padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(event.title, color = White, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

/** The calendar with no events, in the preview pane. */
@Preview(showBackground = true, heightDp = 900)
@Composable
fun CalendarPagePreview() {
    CalendarPage(events = emptyList())
}