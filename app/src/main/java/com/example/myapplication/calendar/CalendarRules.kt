/*
 * Calendar: which events fall on which days, how the month grid is laid out and how dates and times are written.
 * No Firebase or screen code in this file, so it can be unit tested. The calendar page and its view model use these.
 */
package com.example.myapplication.calendar

import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventSession
import com.example.myapplication.events.properties.EventStatus
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * One date of one event, as shown on a day of the calendar.
 *
 * @property event The event.
 * @property session The date of the event that falls on the day.
 */
data class DayEntry(val event: Event, val session: EventSession)

/**
 * The rules of the calendar.
 *
 * @property MAXIMUM_SESSION_DAYS The most days one date of an event is shown on, so a wrong end date cannot fill
 * the calendar.
 */
object CalendarRules {

    const val MAXIMUM_SESSION_DAYS = 31

    /**
     * Gets every date of an event. Older events have no list of dates, so their own start and end are used.
     *
     * @param event The event.
     * @return The event's dates.
     */
    fun dateRanges(event: Event): List<EventSession> {
        return event.sessions.ifEmpty { listOf(EventSession(event.startTime, event.endTime)) }
    }

    /**
     * Turns a day into one number that is easy to compare and to use as a map key, for example 25 November 2026
     * is 20261125.
     *
     * @param year The year.
     * @param month The month, 0 for January.
     * @param day The day of the month.
     * @return The day as one number.
     */
    fun dayKey(year: Int, month: Int, day: Int): Int {
        return year * 10000 + (month + 1) * 100 + day
    }

    /**
     * Gets the day number of a calendar, see dayKey with a year, month and day.
     *
     * @param calendar The calendar set to a time.
     * @return The day as one number.
     */
    fun dayKey(calendar: Calendar): Int {
        return dayKey(
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
    }

    /**
     * Works out which events fall on which days. A date that runs over several days is on every one of them,
     * up to MAXIMUM_SESSION_DAYS.
     *
     * @param events The events to show.
     * @param zone The time zone the days are counted in. The phone's own by default.
     * @return The entries of each day by its day number, earliest start first. A day without events is not in it.
     */
    fun groupByDay(events: List<Event>, zone: TimeZone = TimeZone.getDefault()): Map<Int, List<DayEntry>> {
        val days = mutableMapOf<Int, MutableList<DayEntry>>()
        for (event in events) {
            for (session in dateRanges(event)) {
                val calendar = Calendar.getInstance(zone)
                calendar.timeInMillis = session.startTime
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                var dayCount = 0
                while (calendar.timeInMillis < session.endTime && dayCount < MAXIMUM_SESSION_DAYS) {
                    days.getOrPut(dayKey(calendar)) { mutableListOf() }.add(DayEntry(event, session))
                    calendar.add(Calendar.DAY_OF_MONTH, 1)
                    dayCount++
                }
            }
        }
        return days.mapValues { (_, entries) -> entries.sortedBy { entry -> entry.session.startTime } }
    }

    /**
     * Keeps the events a student's calendar shows.
     *
     * @param events The events the student signed up for.
     * @return Only the approved ones, soonest first.
     */
    fun approvedSoonestFirst(events: List<Event>): List<Event> {
        return events.filter { event -> event.status == EventStatus.APPROVED }
            .sortedBy { event -> event.startTime }
    }

    /**
     * Picks the colour of a club's events, so the same club always has the same colour.
     *
     * @param clubId Id of the club.
     * @param colorCount How many colours there are.
     * @return The position of the colour, from 0 to colorCount - 1.
     */
    fun colorIndex(clubId: String, colorCount: Int): Int {
        return (clubId.hashCode() and Int.MAX_VALUE) % colorCount
    }

    /**
     * Counts the empty boxes before the first day of a month, in a grid whose weeks start on Sunday.
     *
     * @param year The year.
     * @param month The month, 0 for January.
     * @return 0 when the month starts on a Sunday, up to 6 when it starts on a Saturday.
     */
    fun firstDayOffset(year: Int, month: Int): Int {
        return firstOfMonth(year, month).get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    }

    /**
     * Counts the days of a month.
     *
     * @param year The year.
     * @param month The month, 0 for January.
     * @return The number of days, 28 to 31.
     */
    fun daysInMonth(year: Int, month: Int): Int {
        return firstOfMonth(year, month).getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /**
     * Counts the weeks the month grid needs.
     *
     * @param offset The empty boxes before the first day, see firstDayOffset.
     * @param days The days in the month.
     * @return The number of rows of seven.
     */
    fun weekRows(offset: Int, days: Int): Int {
        return (offset + days + 6) / 7
    }

    /**
     * Writes the date of an event's date range, for example "25 November", or "25 Nov - 27 Nov" when it runs over
     * several days.
     *
     * @param session The date range.
     * @param zone The time zone to write it in. The phone's own by default.
     * @param locale The language of the month names. The phone's own by default.
     * @return The date as text.
     */
    fun dateText(
        session: EventSession,
        zone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): String {
        val start = Calendar.getInstance(zone).apply { timeInMillis = session.startTime }
        val end = Calendar.getInstance(zone).apply { timeInMillis = session.endTime }
        if (dayKey(start) == dayKey(end)) {
            return format("d MMMM", session.startTime, zone, locale)
        }
        return format("d MMM", session.startTime, zone, locale) + " - " +
                format("d MMM", session.endTime, zone, locale)
    }

    /**
     * Writes the times of an event's date range, for example "10:00 - 18:00".
     *
     * @param session The date range.
     * @param zone The time zone to write it in. The phone's own by default.
     * @param locale The language to write it in. The phone's own by default.
     * @return The start and end times as text.
     */
    fun timeText(
        session: EventSession,
        zone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): String {
        return format("HH:mm", session.startTime, zone, locale) + " - " +
                format("HH:mm", session.endTime, zone, locale)
    }

    /**
     * Makes a calendar set to the first day of a month.
     *
     * @param year The year.
     * @param month The month, 0 for January.
     * @return The calendar.
     */
    private fun firstOfMonth(year: Int, month: Int): Calendar {
        return Calendar.getInstance().apply {
            clear()
            set(year, month, 1)
        }
    }

    /**
     * Writes a time with a date pattern.
     *
     * @param pattern The SimpleDateFormat pattern.
     * @param timeMillis The time in milliseconds.
     * @param zone The time zone to write it in.
     * @param locale The language to write it in.
     * @return The text.
     */
    private fun format(pattern: String, timeMillis: Long, zone: TimeZone, locale: Locale): String {
        val format = SimpleDateFormat(pattern, locale)
        format.timeZone = zone
        return format.format(Date(timeMillis))
    }
}
