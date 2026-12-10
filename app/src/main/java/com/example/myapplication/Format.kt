package com.example.myapplication

import com.example.myapplication.events.properties.EventSession
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Functions that convert dates and times to and from text.
 *
 * @property DATE_FORMAT Date-time format typed in the forms, yyyy-MM-dd HH:mm.
 * @property TIME_FORMAT Date-time format shown in the people tables, dd/MM/yy HH:mm.
 */
object Format {

    const val DATE_FORMAT = "yyyy-MM-dd HH:mm"
    private const val TIME_FORMAT = "dd/MM/yy HH:mm"

    // ---------- Dates and sessions ----------

    /**
     * Converts a date-time string into milliseconds
     *
     * @param text Date-time text in yyyy-MM-dd HH:mm format.
     * @param zone Time zone used when parsing the date.
     * @return Parsed timestamp, or null if the text is invalid.
     */
    fun toFormattedDate(
        text: String,
        zone: TimeZone = TimeZone.getDefault()
    ): Long? {
        // Trim text
        val trimmed = text.trim()
        val format = SimpleDateFormat(DATE_FORMAT, Locale.US).apply {
            isLenient = false
            timeZone = zone
        }
        // prevent extra character at the back
        val position = ParsePosition(0)
        val date = format.parse(trimmed, position)
        return if (date == null || position.index != trimmed.length) null else date.time
    }

    /**
     * Converts a day in milliseconds into text
     *
     * @param dayUtc Day in UTC milliseconds.
     * @param pattern Date format of the text, dd/MM/yyyy if not given.
     * @return The day written in the pattern.
     */
    fun formatDay(dayUtc: Long, pattern: String = "dd/MM/yyyy"): String {
        val dayFormat = SimpleDateFormat(pattern, Locale.US)
        dayFormat.timeZone = TimeZone.getTimeZone("UTC")
        return dayFormat.format(Date(dayUtc))
    }

    /**
     * Converts an event session into text for display
     *
     * @param session Session with a start and end time.
     * @param zone Time zone used when formatting the times.
     * @return The day once if the session starts and ends on the same day, otherwise both days.
     */
    fun formatSession(session: EventSession, zone: TimeZone = TimeZone.getDefault()): String {
        val dayFormat = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        dayFormat.timeZone = zone

        val timeFormat = SimpleDateFormat("HH:mm", Locale.US)
        timeFormat.timeZone = zone

        val startDay = dayFormat.format(Date(session.startTime))
        val endDay = dayFormat.format(Date(session.endTime))
        val start = timeFormat.format(Date(session.startTime))
        val end = timeFormat.format(Date(session.endTime))

        if (startDay == endDay) {
            return "$startDay, $start - $end"
        }

        return "$startDay, $start - $endDay, $end"
    }

    // ---------- Check in and out times ----------

    /**
     * Converts a check in or out time into text for the participants table
     *
     * @param millis Time in milliseconds, or null if there is no time.
     * @param zone Time zone used when formatting the time.
     * @return The time like 24/10/26 10:30, or a dash if there is none.
     */
    fun formatTime(millis: Long?, zone: TimeZone = TimeZone.getDefault()): String {
        if (millis == null) {
            return "-"
        }
        val format = SimpleDateFormat(TIME_FORMAT, Locale.US)
        format.timeZone = zone
        return format.format(Date(millis))
    }

    /**
     * Converts a time into text as it is typed in the edit box
     *
     * @param millis Time in milliseconds, or null if there is no time.
     * @param zone Time zone used when formatting the time.
     * @return The time like 2026-10-24 10:30, or blank if there is none.
     */
    fun formatForInput(millis: Long?, zone: TimeZone = TimeZone.getDefault()): String {
        if (millis == null) {
            return ""
        }
        val format = SimpleDateFormat(DATE_FORMAT, Locale.US)
        format.timeZone = zone
        return format.format(Date(millis))
    }
}
