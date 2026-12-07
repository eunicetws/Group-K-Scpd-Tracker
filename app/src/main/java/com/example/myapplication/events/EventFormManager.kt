package com.example.myapplication.events

import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventField
import com.example.myapplication.events.properties.EventFormInput
import com.example.myapplication.events.properties.EventFormResult
import com.example.myapplication.events.properties.EventSession
import com.example.myapplication.events.properties.NewEvent
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.floor
import kotlin.text.trim

object EventForm {

    const val DATE_FORMAT = "yyyy-MM-dd HH:mm"
    private const val MAXIMUM_DAYS_SESSION = 31
    private const val ONE_DAY_MILLISECONDS = 24 * 60 * 60 * 1000L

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
     * Converts form input into a validated event object.
     *
     * @param input Event form data entered by the user.
     * @param zone Time zone used when parsing dates.
     * @return Validation result containing errors and parsed event data.
     */
    fun readEventFromInput(
        input: EventFormInput,
        zone: TimeZone = TimeZone.getDefault()
    ): EventFormResult {
        val errors = linkedMapOf<EventField, String>()

        // Date
        var start = 0L
        var end = 0L
        var sessions = input.sessions

        if (input.sessions.isNotEmpty()) {
            start = input.sessions[0].startTime
            end = input.sessions[0].endTime

            //find earliest start time and latest end time in all session
            for ((startTime, endTime) in input.sessions) {
                if (startTime < start) {
                    start = startTime
                }
                if (endTime > end) {
                    end = endTime
                }
            }

        } else if (input.start.isNotBlank() || input.end.isNotBlank()) {
            // create a single session from the entered start and end date/time
            val typedStart = toFormattedDate(input.start, zone)
            val typedEnd = toFormattedDate(input.end, zone)

            if (typedStart != null && typedEnd != null) {
                start = typedStart
                end = typedEnd
                sessions = listOf(EventSession(typedStart, typedEnd))
            }
        }

        // check if capacity has a number
        var capacity = 0
        if (input.capacity.isNotBlank()) {
            val capacityResult = input.capacity.trim().toIntOrNull()

            if (capacityResult == null) {
                errors[EventField.CAPACITY] = EventRules.CAPACITY_NOT_NUMBER
            } else {
                capacity = capacityResult
            }
        }

        // scpd points
        var points = 0
        if (input.points.isNotBlank()) {
            val pointsResult = input.points.trim().toIntOrNull()

            if (pointsResult == null) {
                errors[EventField.POINTS] = EventRules.POINTS_NOT_NUMBER
            } else {
                points = pointsResult
            }
        }

        var memberPrice = 0.0
        val memberPriceResult = parsePrice(input.memberPrice)

        if (memberPriceResult == null) {
            errors[EventField.MEMBER_PRICE] = EventRules.PRICE_NOT_NUMBER
        } else {
            memberPrice = memberPriceResult
        }

        var nonMemberPrice = 0.0
        val nonMemberPriceResult = parsePrice(input.nonMemberPrice)
        if (nonMemberPriceResult == null) {
            errors[EventField.NON_MEMBER_PRICE] = EventRules.PRICE_NOT_NUMBER
        } else {
            nonMemberPrice = nonMemberPriceResult
        }

        var targetParticipants = 0
        if (input.targetParticipants.isNotBlank()) {
            val targetResult = input.targetParticipants.trim().toIntOrNull()
            if (targetResult == null) {
                errors[EventField.TARGET_PARTICIPANTS] = EventRules.TARGET_NOT_NUMBER
            } else {
                targetParticipants = targetResult
            }
        }

        val event = NewEvent(
            title = input.title.trim(),
            description = input.description.trim(),
            venue = input.venue.trim(),
            startTime = start,
            endTime = end,
            capacity = capacity,
            pointsRequested = points,
            sessions = sessions,
            memberPrice = memberPrice,
            nonMemberPrice = nonMemberPrice,
            targetParticipants = targetParticipants,
            category = input.category.trim(),
            activityType = input.activityType.trim()
        )

        return EventFormResult(errors, event)
    }

    /**
     * Creates event sessions for each day within a date range.
     *
     * @param firstDayUtc First day in UTC milliseconds.
     * @param lastDayUtc Last day in UTC milliseconds.
     * @param startMinutes Daily start time in minutes from midnight.
     * @param endMinutes Daily end time in minutes from midnight.
     * @param zone Time zone used when generating session dates.
     * @return List of generated event sessions.
     */
    fun createSessions(
        firstDayUtc: Long,
        lastDayUtc: Long,
        startMinutes: Int,
        endMinutes: Int,
        zone: TimeZone = TimeZone.getDefault()

    ): List<EventSession> {
        val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        dayFormat.timeZone = TimeZone.getTimeZone("UTC")
        val startText = minutesToTime(startMinutes)
        val endText = minutesToTime(endMinutes)

        val sessions = mutableListOf<EventSession>()
        var day = firstDayUtc

        while (day <= lastDayUtc && sessions.size < MAXIMUM_DAYS_SESSION) {
            val dayText = dayFormat.format(Date(day))
            val start = toFormattedDate("$dayText $startText", zone)
            val end = toFormattedDate("$dayText $endText", zone)
            if (start != null && end != null) {
                sessions.add(EventSession(start, end))
            }
            day += ONE_DAY_MILLISECONDS
        }
        return sessions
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

    /**
     * Creates one event session from a start day and time and an end day and time
     *
     * @param startDayUtc Start day in UTC milliseconds.
     * @param startMinutes Start time in minutes from midnight.
     * @param endDayUtc End day in UTC milliseconds.
     * @param endMinutes End time in minutes from midnight.
     * @param zone Time zone used when generating the session.
     * @return The event session, or null if a date or time is invalid. It does not check that the end is after the start.
     */
    fun makeSession(
        startDayUtc: Long,
        startMinutes: Int,
        endDayUtc: Long,
        endMinutes: Int,
        zone: TimeZone = TimeZone.getDefault()
    ): EventSession? {
        val start = toFormattedDate(formatDay(startDayUtc, "yyyy-MM-dd") + " " + minutesToTime(startMinutes), zone)
        val end = toFormattedDate(formatDay(endDayUtc, "yyyy-MM-dd") + " " + minutesToTime(endMinutes), zone)
        if (start == null || end == null) {
            return null
        }
        return EventSession(start, end)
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
     * Writes a number with at least two digits
     *
     * @param number Number to write.
     * @return The number with a 0 in front if it is below 10.
     */
    fun isTwoDigit(number: Int): String {
        if (number < 10) {
            return "0$number"
        }
        return number.toString()
    }

    /**
     * Converts minutes from midnight into time text
     *
     * @param minutes Minutes from midnight.
     * @return Time in HH:mm format.
     */
    private fun minutesToTime(minutes: Int): String {
        val hour = minutes / 60
        val minute = minutes % 60
        return String.format(Locale.US, "%02d:%02d", hour, minute)
    }


    /**
     * Converts a saved event back into form input.
     *
     * Numbers that were never filled in (0) are left blank, the same as before they were typed.
     *
     * @param event Saved event.
     * @return Form input filled with the event's details.
     */
    fun fromEvent(event: Event): EventFormInput {
        var sessions = event.sessions
        if (sessions.isEmpty() && event.startTime > 0L) {
            sessions = listOf(EventSession(event.startTime, event.endTime))
        }
        return EventFormInput(
            title = event.title,
            description = event.description,
            venue = event.venue,
            sessions = sessions,
            capacity = numberToText(event.capacity),
            points = numberToText(event.pointsRequested),
            memberPrice = formatPrice(event.memberPrice),
            nonMemberPrice = formatPrice(event.nonMemberPrice),
            targetParticipants = numberToText(event.targetParticipants),
            category = event.category,
            activityType = event.activityType
        )
    }

    /**
     * Converts a whole number into form text
     *
     * @param number Saved number.
     * @return The number as text, or blank for 0 so an empty box and a saved 0 look the same.
     */
    fun numberToText(number: Int): String {
        if (number == 0) {
            return ""
        }
        return number.toString()
    }

    /**
     * Converts a price into form text
     *
     * @param price Saved price.
     * @return Blank if free, "12" for 12.0 and "12.50" for 12.5, all of which parsePrice reads back.
     */
    fun formatPrice(price: Double): String {
        if (price <= 0.0) {
            return ""
        }
        if (price == floor(price)) {
            return price.toLong().toString()
        }
        return String.format(Locale.US, "%.2f", price)
    }

    /**
     * Converts price text into a number
     *
     * @param text Price typed in the form.
     * @return The price, 0 if the text is blank, or null if the text is not a number.
     */
    fun parsePrice(text: String): Double? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return 0.0
        }
        return trimmed.toDoubleOrNull()
    }
}