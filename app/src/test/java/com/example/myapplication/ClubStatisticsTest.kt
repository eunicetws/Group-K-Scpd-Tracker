package com.example.myapplication

import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.participations.Participation
import com.example.myapplication.ui.clubs.ClubStatistics
import com.example.myapplication.ui.clubs.EventStat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class ClubStatisticsTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val hour = 60 * 60 * 1000L

    // 2000-01-01, 2000-02-01 and 2001-01-01 at 00:00 in UTC
    private val january2000 = 946_684_800_000L
    private val february2000 = 949_363_200_000L
    private val january2001 = 978_307_200_000L

    // a time after every event below
    private val now = 2_000_000_000_000L

    private fun event(
        id: String,
        start: Long,
        activityType: String = "Festive",
        target: Int = 0,
        status: EventStatus = EventStatus.APPROVED
    ): Event {
        return Event(
            id = id,
            title = "Event $id",
            startTime = start,
            endTime = start + 2 * hour,
            activityType = activityType,
            targetParticipants = target,
            status = status
        )
    }

    private fun stat(
        id: String,
        start: Long,
        participants: Int,
        members: Int = 0,
        activityType: String = "Festive",
        target: Int = 0
    ): EventStat {
        return EventStat(event(id, start, activityType, target), participants, members)
    }

    private fun attended(uid: String, eventId: String): Participation {
        return Participation(uid = uid, eventId = eventId, attended = true)
    }

    // ---------- buildEventStats ----------

    // attendance is not taken in the app yet, so a sign-up is what counts
    @Test
    fun everyoneWhoSignedUp_isCounted_attendedOrNot() {
        val events = listOf(event("1", january2000))
        val participations = listOf(
            attended("a", "1"),
            attended("b", "1"),
            Participation(uid = "c", eventId = "1", attended = false)
        )

        val stats = ClubStatistics.buildEventStats(events, participations, emptySet(), now)

        assertEquals(3, stats[0].participants)
    }

    @Test
    fun signUpsWhoAreNotMembers_areNotCountedAsMembers() {
        val events = listOf(event("1", january2000))
        val participations = listOf(
            Participation(uid = "a", eventId = "1", attended = false),
            Participation(uid = "b", eventId = "1", attended = false)
        )

        val stats = ClubStatistics.buildEventStats(events, participations, setOf("a"), now)

        assertEquals(2, stats[0].participants)
        assertEquals(1, stats[0].memberParticipants)
    }

    @Test
    fun attendersWhoAreMembers_areCountedAsMembers() {
        val events = listOf(event("1", january2000))
        val participations = listOf(attended("a", "1"), attended("b", "1"), attended("c", "1"))

        val stats = ClubStatistics.buildEventStats(events, participations, setOf("a", "b"), now)

        assertEquals(3, stats[0].participants)
        assertEquals(2, stats[0].memberParticipants)
    }

    @Test
    fun otherEventsParticipations_areNotCounted() {
        val events = listOf(event("1", january2000))
        val participations = listOf(attended("a", "1"), attended("a", "2"))

        val stats = ClubStatistics.buildEventStats(events, participations, emptySet(), now)

        assertEquals(1, stats[0].participants)
    }

    @Test
    fun eventWithNobody_hasZeroParticipants() {
        val stats = ClubStatistics.buildEventStats(listOf(event("1", january2000)), emptyList(), emptySet(), now)

        assertEquals(1, stats.size)
        assertEquals(0, stats[0].participants)
    }

    // pending, denied, cancelled and events not over yet have no result
    @Test
    fun eventsWithNoResult_areLeftOut() {
        val events = listOf(
            event("pending", january2000, status = EventStatus.PENDING),
            event("denied", january2000, status = EventStatus.REJECTED),
            event("cancelled", january2000, status = EventStatus.CANCELLED),
            event("future", now + 24 * hour),
            event("done", january2000)
        )

        val stats = ClubStatistics.buildEventStats(events, emptyList(), emptySet(), now)

        assertEquals(1, stats.size)
        assertEquals("done", stats[0].event.id)
    }

    // ---------- inMonth and inYear ----------

    @Test
    fun inMonth_keepsOnlyThatMonth() {
        val stats = listOf(
            stat("jan", january2000 + 5 * hour, 1),
            stat("feb", february2000 + 5 * hour, 1)
        )

        val january = ClubStatistics.inMonth(stats, 2000, 1, utc)

        assertEquals(1, january.size)
        assertEquals("jan", january[0].event.id)
    }

    @Test
    fun inMonth_sameMonthOfAnotherYear_isLeftOut() {
        val stats = listOf(stat("jan2000", january2000, 1), stat("jan2001", january2001, 1))

        val january2001Stats = ClubStatistics.inMonth(stats, 2001, 1, utc)

        assertEquals(1, january2001Stats.size)
        assertEquals("jan2001", january2001Stats[0].event.id)
    }

    @Test
    fun inMonth_isSoonestFirst() {
        val stats = listOf(stat("late", january2000 + 100 * hour, 1), stat("early", january2000 + hour, 1))

        val january = ClubStatistics.inMonth(stats, 2000, 1, utc)

        assertEquals(listOf("early", "late"), listOf(january[0].event.id, january[1].event.id))
    }

    @Test
    fun inYear_keepsEveryMonthOfThatYear() {
        val stats = listOf(
            stat("jan", january2000, 1),
            stat("feb", february2000, 1),
            stat("next", january2001, 1)
        )

        val year2000 = ClubStatistics.inYear(stats, 2000, utc)

        assertEquals(2, year2000.size)
    }

    // ---------- percent ----------

    @Test
    fun percent_roundsToAWholeNumber() {
        assertEquals(33, ClubStatistics.percent(1, 3))
        assertEquals(67, ClubStatistics.percent(2, 3))
        assertEquals(100, ClubStatistics.percent(5, 5))
    }

    @Test
    fun percent_withNothingToCompare_isZero() {
        assertEquals(0, ClubStatistics.percent(0, 0))
        assertEquals(0, ClubStatistics.percent(3, 0))
    }

    // ---------- summarize ----------

    @Test
    fun summarize_noEvents_isAllZero() {
        val summary = ClubStatistics.summarize(emptyList())

        assertEquals(0, summary.totalEvents)
        assertEquals(0.0, summary.averageParticipants, 0.0)
        assertEquals(0, summary.memberPercent)
        assertEquals(0, summary.nonMemberPercent)
        assertNull(summary.best)
        assertNull(summary.worst)
    }

    @Test
    fun summarize_totalsAndAverages() {
        val stats = listOf(
            stat("1", january2000, participants = 10, members = 5, target = 20),
            stat("2", february2000, participants = 20, members = 10, target = 40)
        )

        val summary = ClubStatistics.summarize(stats)

        assertEquals(2, summary.totalEvents)
        assertEquals(30, summary.totalParticipants)
        assertEquals(15.0, summary.averageParticipants, 0.0)
        assertEquals(30.0, summary.averageTarget, 0.0)
    }

    @Test
    fun summarize_membersAndNonMembersAddUpTo100() {
        val stats = listOf(stat("1", january2000, participants = 3, members = 1))

        val summary = ClubStatistics.summarize(stats)

        assertEquals(33, summary.memberPercent)
        assertEquals(67, summary.nonMemberPercent)
    }

    @Test
    fun summarize_noParticipants_hasNoPercentages() {
        val summary = ClubStatistics.summarize(listOf(stat("1", january2000, participants = 0)))

        assertEquals(0, summary.memberPercent)
        assertEquals(0, summary.nonMemberPercent)
    }

    @Test
    fun summarize_bestAndWorstEvent() {
        val stats = listOf(
            stat("middle", january2000, participants = 15),
            stat("best", january2000, participants = 40),
            stat("worst", january2000, participants = 2)
        )

        val summary = ClubStatistics.summarize(stats)

        assertEquals("best", idOf(summary.best))
        assertEquals("worst", idOf(summary.worst))
    }

    @Test
    fun summarize_oneEvent_isBothBestAndWorst() {
        val summary = ClubStatistics.summarize(listOf(stat("only", january2000, participants = 7)))

        assertTrue(summary.best == summary.worst)
        assertEquals("only", idOf(summary.best))
    }

    // the id of the event, or a dash if there is none
    private fun idOf(stat: EventStat?): String {
        if (stat == null) {
            return "-"
        }
        return stat.event.id
    }

    // ---------- participantsByActivityType ----------

    @Test
    fun participantsByActivityType_addsUpEachType() {
        val stats = listOf(
            stat("1", january2000, 10, activityType = "Festive"),
            stat("2", january2000, 5, activityType = "Talk"),
            stat("3", january2000, 7, activityType = "Festive")
        )

        val totals = ClubStatistics.participantsByActivityType(stats)

        assertEquals(17, totals["Festive"])
        assertEquals(5, totals["Talk"])
    }

    @Test
    fun participantsByActivityType_blankTypeIsOther() {
        val totals = ClubStatistics.participantsByActivityType(listOf(stat("1", january2000, 4, activityType = " ")))

        assertEquals(4, totals[ClubStatistics.OTHER_TYPE])
    }

    @Test
    fun participantsByActivityType_leavesOutTypesWithNobody() {
        val totals = ClubStatistics.participantsByActivityType(listOf(stat("1", january2000, 0, activityType = "Talk")))

        assertTrue(totals.isEmpty())
    }

    // ---------- formatAverage ----------

    @Test
    fun formatAverage_wholeNumberHasNoDecimal() {
        assertEquals("12", ClubStatistics.formatAverage(12.0))
    }

    @Test
    fun formatAverage_keepsOneDecimal() {
        assertEquals("12.5", ClubStatistics.formatAverage(12.5))
        assertEquals("12.3", ClubStatistics.formatAverage(12.34))
    }

    @Test
    fun formatAverage_roundsUpToAWholeNumber() {
        assertEquals("13", ClubStatistics.formatAverage(12.96))
    }
}
