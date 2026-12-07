package com.example.myapplication

import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventForm
import com.example.myapplication.events.properties.EventSession
import com.example.myapplication.events.properties.EventStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class EventFormTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val malaysia = TimeZone.getTimeZone("GMT+08:00")

    private val hour = 60 * 60 * 1000L
    private val oneDay = 24 * hour

    // 2000-01-01 00:00 in UTC, in milliseconds
    private val firstOfJanuary2000 = 946_684_800_000L

    // ---------- parseDateTime ----------

    @Test
    fun parseDateTime_readsADate() {
        assertEquals(firstOfJanuary2000, EventForm.toFormattedDate("2000-01-01 00:00", utc))
    }

    @Test
    fun parseDateTime_readsHoursAndMinutes() {
        val expected = firstOfJanuary2000 + hour + 30 * 60 * 1000L

        assertEquals(expected, EventForm.toFormattedDate("2000-01-01 01:30", utc))
    }

    // 08:00 in Malaysia is midnight in UTC
    @Test
    fun parseDateTime_usesTheGivenTimeZone() {
        assertEquals(firstOfJanuary2000, EventForm.toFormattedDate("2000-01-01 08:00", malaysia))
    }

    @Test
    fun parseDateTime_ignoresSpacesAroundTheText() {
        assertEquals(firstOfJanuary2000, EventForm.toFormattedDate("  2000-01-01 00:00  ", utc))
    }

    @Test
    fun parseDateTime_rejectsBlankText() {
        assertNull(EventForm.toFormattedDate("", utc))
        assertNull(EventForm.toFormattedDate("   ", utc))
    }

    @Test
    fun parseDateTime_rejectsTheWrongFormat() {
        assertNull(EventForm.toFormattedDate("01/01/2000 10:00", utc))
        assertNull(EventForm.toFormattedDate("2000-01-01", utc))
    }

    // anything left at the back means it was not typed correctly
    @Test
    fun parseDateTime_rejectsExtraTextAtTheBack() {
        assertNull(EventForm.toFormattedDate("2000-01-01 10:00 pm", utc))
    }

    // 30 February does not exist
    @Test
    fun parseDateTime_rejectsADayThatDoesNotExist() {
        assertNull(EventForm.toFormattedDate("2000-02-30 10:00", utc))
    }

    @Test
    fun parseDateTime_rejectsATimeThatDoesNotExist() {
        assertNull(EventForm.toFormattedDate("2000-01-01 25:00", utc))
        assertNull(EventForm.toFormattedDate("2000-01-01 10:75", utc))
    }

    // ---------- formatSession ----------

    @Test
    fun formatSession_sameDay_showsTheDayOnce() {
        val session = EventSession(firstOfJanuary2000 + 9 * hour, firstOfJanuary2000 + 11 * hour)

        assertEquals("01/01/2000, 09:00 - 11:00", EventForm.formatSession(session, utc))
    }

    @Test
    fun formatSession_overMidnight_showsBothDays() {
        val session = EventSession(firstOfJanuary2000 + 22 * hour, firstOfJanuary2000 + 25 * hour)

        assertEquals("01/01/2000, 22:00 - 02/01/2000, 01:00", EventForm.formatSession(session, utc))
    }

    @Test
    fun formatSession_usesTheGivenTimeZone() {
        val session = EventSession(firstOfJanuary2000, firstOfJanuary2000 + 2 * hour)

        assertEquals("01/01/2000, 08:00 - 10:00", EventForm.formatSession(session, malaysia))
    }

    // ---------- makeSession ----------

    @Test
    fun makeSession_joinsTheDaysAndTimes() {
        val session = EventForm.makeSession(firstOfJanuary2000, 9 * 60, firstOfJanuary2000, 11 * 60, utc)

        assertEquals(EventSession(firstOfJanuary2000 + 9 * hour, firstOfJanuary2000 + 11 * hour), session)
    }

    @Test
    fun makeSession_canEndOnAnotherDay() {
        val session = EventForm.makeSession(firstOfJanuary2000, 22 * 60, firstOfJanuary2000 + oneDay, 60, utc)

        assertEquals(EventSession(firstOfJanuary2000 + 22 * hour, firstOfJanuary2000 + oneDay + hour), session)
    }

    @Test
    fun makeSession_keepsTheMinutes() {
        val session = EventForm.makeSession(firstOfJanuary2000, 9 * 60 + 5, firstOfJanuary2000, 10 * 60 + 45, utc)

        if (session == null) {
            throw AssertionError("The session should be made")
        }
        assertEquals(firstOfJanuary2000 + 9 * hour + 5 * 60 * 1000L, session.startTime)
        assertEquals(firstOfJanuary2000 + 10 * hour + 45 * 60 * 1000L, session.endTime)
    }

    // ---------- fromEvent, formatPrice and formatWholeNumber ----------

    @Test
    fun formatPrice_freeIsBlank() {
        assertEquals("", EventForm.formatPrice(0.0))
    }

    @Test
    fun formatPrice_wholeRinggitHasNoDecimals() {
        assertEquals("12", EventForm.formatPrice(12.0))
    }

    @Test
    fun formatPrice_senKeepsTwoDecimals() {
        assertEquals("12.50", EventForm.formatPrice(12.5))
        assertEquals("0.05", EventForm.formatPrice(0.05))
    }

    // what the form shows must be read back as the same price
    @Test
    fun formatPrice_isReadBackBySameValue() {
        val prices = listOf(0.0, 5.0, 12.5, 12.55, 0.05, 9999.99)
        for (price in prices) {
            assertEquals(price, EventForm.parsePrice(EventForm.formatPrice(price)))
        }
    }

    @Test
    fun formatWholeNumber_zeroIsBlank() {
        assertEquals("", EventForm.numberToText(0))
        assertEquals("50", EventForm.numberToText(50))
    }

    @Test
    fun fromEvent_fillsEveryBox() {
        val session = EventSession(firstOfJanuary2000, firstOfJanuary2000 + 2 * hour)
        val event = Event(
            id = "1",
            title = "Music Festival",
            description = "A day of music",
            venue = "F3C09",
            sessions = listOf(session),
            capacity = 50,
            pointsRequested = 2,
            memberPrice = 12.5,
            nonMemberPrice = 20.0,
            targetParticipants = 40,
            category = "Music",
            activityType = "Festive"
        )

        val form = EventForm.fromEvent(event)

        assertEquals("Music Festival", form.title)
        assertEquals("A day of music", form.description)
        assertEquals("F3C09", form.venue)
        assertEquals(listOf(session), form.sessions)
        assertEquals("50", form.capacity)
        assertEquals("2", form.points)
        assertEquals("12.50", form.memberPrice)
        assertEquals("20", form.nonMemberPrice)
        assertEquals("40", form.targetParticipants)
        assertEquals("Music", form.category)
        assertEquals("Festive", form.activityType)
    }

    // a draft only has a title, the other boxes stay blank
    @Test
    fun fromEvent_draftWithOnlyATitle_leavesTheRestBlank() {
        val form = EventForm.fromEvent(Event(id = "1", title = "Jazz Night", status = EventStatus.DRAFT))

        assertEquals("Jazz Night", form.title)
        assertEquals("", form.capacity)
        assertEquals("", form.points)
        assertEquals("", form.memberPrice)
        assertEquals("", form.targetParticipants)
        assertTrue(form.sessions.isEmpty())
    }

    // older events have a start and end time but no list of dates
    @Test
    fun fromEvent_olderEventWithoutSessions_usesItsStartAndEnd() {
        val event = Event(id = "1", startTime = firstOfJanuary2000, endTime = firstOfJanuary2000 + hour)

        val form = EventForm.fromEvent(event)

        assertEquals(listOf(EventSession(firstOfJanuary2000, firstOfJanuary2000 + hour)), form.sessions)
    }

    // ---------- formatDay ----------

    @Test
    fun formatDay_usesDayMonthYearByDefault() {
        assertEquals("01/01/2000", EventForm.formatDay(firstOfJanuary2000))
    }

    @Test
    fun formatDay_canUseAnotherPattern() {
        assertEquals("2000-01-01", EventForm.formatDay(firstOfJanuary2000, "yyyy-MM-dd"))
    }
}
