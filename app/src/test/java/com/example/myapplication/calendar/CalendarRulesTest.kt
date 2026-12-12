package com.example.myapplication.calendar

import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventSession
import com.example.myapplication.events.properties.EventStatus
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarRulesTest {

    // A fixed time zone, so the tests give the same answer on every computer
    private val utc = TimeZone.getTimeZone("UTC")

    // A time in November 2026, or in another month when one is given
    private fun time(day: Int, hour: Int, month: Int = Calendar.NOVEMBER): Long {
        val calendar = Calendar.getInstance(utc)
        calendar.clear()
        calendar.set(2026, month, day, hour, 0)
        return calendar.timeInMillis
    }

    private fun event(id: String, start: Long, end: Long) = Event(id = id, startTime = start, endTime = end)

    // groupByDay

    @Test
    fun groupByDay_oneDayEvent_isOnThatDayOnly() {
        val days = CalendarRules.groupByDay(listOf(event("1", time(25, 10), time(25, 12))), utc)

        assertEquals(setOf(20261125), days.keys)
    }

    @Test
    fun groupByDay_eventOverSeveralDays_isOnEveryDay() {
        val days = CalendarRules.groupByDay(listOf(event("1", time(25, 10), time(27, 12))), utc)

        assertEquals(setOf(20261125, 20261126, 20261127), days.keys)
    }

    @Test
    fun groupByDay_eventWithSeveralDates_usesTheDates() {
        val event = event("1", time(1, 10), time(30, 12)).copy(
            sessions = listOf(
                EventSession(time(3, 10), time(3, 12)),
                EventSession(time(10, 10), time(10, 12))
            )
        )

        val days = CalendarRules.groupByDay(listOf(event), utc)

        assertEquals(setOf(20261103, 20261110), days.keys)
    }

    @Test
    fun groupByDay_sameDay_earliestStartFirst() {
        val late = event("late", time(25, 15), time(25, 16))
        val early = event("early", time(25, 9), time(25, 10))

        val days = CalendarRules.groupByDay(listOf(late, early), utc)

        assertEquals(listOf("early", "late"), days.getValue(20261125).map { entry -> entry.event.id })
    }

    @Test
    fun groupByDay_veryLongEvent_stopsAtTheMaximum() {
        val long = event("1", time(1, 10), time(1, 10) + 100L * 24 * 60 * 60 * 1000)

        val days = CalendarRules.groupByDay(listOf(long), utc)

        assertEquals(CalendarRules.MAXIMUM_SESSION_DAYS, days.size)
    }

    // approvedSoonestFirst

    @Test
    fun approvedSoonestFirst_keepsOnlyApprovedInOrder() {
        val later = event("later", time(20, 10), time(20, 12)).copy(status = EventStatus.APPROVED)
        val sooner = event("sooner", time(10, 10), time(10, 12)).copy(status = EventStatus.APPROVED)
        val pending = event("pending", time(5, 10), time(5, 12)).copy(status = EventStatus.PENDING)

        val shown = CalendarRules.approvedSoonestFirst(listOf(later, pending, sooner))

        assertEquals(listOf("sooner", "later"), shown.map { event -> event.id })
    }

    // colorIndex

    @Test
    fun colorIndex_isAlwaysWithinTheColours() {
        for (clubId in listOf("", "club1", "club4", "polygenelubricants")) {
            val index = CalendarRules.colorIndex(clubId, 4)
            assertTrue(index in 0..3)
        }
    }

    // month grid

    @Test
    fun firstDayOffset_countsFromSunday() {
        // 1 November 2026 is a Sunday and 1 December 2026 is a Tuesday
        assertEquals(0, CalendarRules.firstDayOffset(2026, Calendar.NOVEMBER))
        assertEquals(2, CalendarRules.firstDayOffset(2026, Calendar.DECEMBER))
    }

    @Test
    fun daysInMonth_handlesALeapYear() {
        assertEquals(28, CalendarRules.daysInMonth(2026, Calendar.FEBRUARY))
        assertEquals(29, CalendarRules.daysInMonth(2028, Calendar.FEBRUARY))
    }

    @Test
    fun weekRows_fitsEveryDay() {
        assertEquals(5, CalendarRules.weekRows(0, 30))
        assertEquals(6, CalendarRules.weekRows(6, 31))
        assertEquals(4, CalendarRules.weekRows(0, 28))
    }

    // dateText and timeText

    @Test
    fun dateText_oneDay_writesTheWholeMonthName() {
        val session = EventSession(time(25, 10), time(25, 18))

        assertEquals("25 November", CalendarRules.dateText(session, utc, Locale.US))
    }

    @Test
    fun dateText_severalDays_writesBothEnds() {
        val session = EventSession(time(25, 10), time(27, 18))

        assertEquals("25 Nov - 27 Nov", CalendarRules.dateText(session, utc, Locale.US))
    }

    @Test
    fun timeText_usesTheTwentyFourHourClock() {
        val session = EventSession(time(25, 9), time(25, 18))

        assertEquals("09:00 - 18:00", CalendarRules.timeText(session, utc, Locale.US))
    }

    // dateRanges and dayKey

    @Test
    fun dateRanges_noListOfDates_usesTheStartAndEnd() {
        val ranges = CalendarRules.dateRanges(event("1", time(25, 10), time(25, 12)))

        assertEquals(listOf(EventSession(time(25, 10), time(25, 12))), ranges)
    }

    @Test
    fun dateRanges_withAListOfDates_usesTheList() {
        val dates = listOf(EventSession(time(3, 10), time(3, 12)), EventSession(time(10, 10), time(10, 12)))
        val event = event("1", time(1, 10), time(30, 12)).copy(sessions = dates)

        assertEquals(dates, CalendarRules.dateRanges(event))
    }

    @Test
    fun dayKey_putsTheYearMonthAndDayInOneNumber() {
        assertEquals(20261125, CalendarRules.dayKey(2026, Calendar.NOVEMBER, 25))
        assertEquals(20270101, CalendarRules.dayKey(2027, Calendar.JANUARY, 1))
    }

    @Test
    fun dayKey_ofACalendar_isTheSameNumber() {
        val calendar = Calendar.getInstance(utc)
        calendar.timeInMillis = time(25, 23)

        assertEquals(20261125, CalendarRules.dayKey(calendar))
    }
}
