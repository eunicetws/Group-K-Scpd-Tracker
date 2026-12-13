package com.example.myapplication.events

import com.example.myapplication.Filter
import com.example.myapplication.Format
import com.example.myapplication.events.properties.SignUps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class EventStatisticsTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val hour = 60 * 60 * 1000L
    private val minute = 60 * 1000L

    // 2000-01-01 00:00 in UTC, in milliseconds
    private val day = 946_684_800_000L

    private fun person(
        uid: String,
        name: String = "Person $uid",
        studentId: String = "2000$uid",
        course: String = "Computer Science",
        isClubMember: Boolean = false,
        attended: Boolean = false,
        checkIn: Long? = null,
        checkOut: Long? = null
    ): SignUps {
        // Someone marked as attended took part, so they have both times unless the test gives its own
        val bothMissing = attended && checkIn == null && checkOut == null
        val signIn = if (bothMissing) day + 10 * hour else checkIn
        val signOut = if (bothMissing) day + 12 * hour else checkOut
        return SignUps(uid, name, studentId, course, isClubMember, attended, signIn, signOut)
    }

    private fun uids(people: List<SignUps>): List<String> {
        val result = mutableListOf<String>()
        for (person in people) {
            result.add(person.uid)
        }
        return result
    }

    // participants, search and sort

    @Test
    fun participants_needBothSignInAndSignOut() {
        val both = person("1", attended = true, checkIn = day, checkOut = day + hour)
        val signInOnly = person("2", attended = true, checkIn = day)
        val signOutOnly = person("3", attended = true, checkOut = day + hour)
        val neither = person("4")
        val people = listOf(both, signInOnly, signOutOnly, neither)

        assertEquals(listOf("1"), uids(ParticipantsManager.participants(people)))
        assertEquals(listOf("1", "2", "3"), uids(ParticipantsManager.signedIn(people)))
    }

    @Test
    fun participants_areThoseMarkedAsAttended() {
        val people = listOf(person("1", attended = true), person("2"), person("3", attended = true))

        assertEquals(listOf("1", "3"), uids(ParticipantsManager.participants(people)))
    }

    @Test
    fun search_findsByNameOrStudentId() {
        val people = listOf(person("1", name = "Jason Todd", studentId = "20119033"), person("2", name = "Terry Olsen"))

        assertEquals(listOf("1"), uids(Filter.search(people, "jason") { person -> listOf(person.name, person.studentId) }))
        assertEquals(listOf("1"), uids(Filter.search(people, "20119") { person -> listOf(person.name, person.studentId) }))
    }

    @Test
    fun search_blankKeepsEveryone() {
        val people = listOf(person("1"), person("2"))

        assertEquals(2, Filter.search(people, "  ") { person -> listOf(person.name, person.studentId) }.size)
    }

    @Test
    fun sortedByName_ignoresCapitalLetters() {
        val people = listOf(person("1", name = "terry"), person("2", name = "Jason"), person("3", name = "Henrik"))

        assertEquals(listOf("3", "2", "1"), uids(Filter.sortByText(people, true) { person -> person.name }))
    }

    // times

    @Test
    fun formatTime_showsDayAndTime() {
        assertEquals("01/01/00 09:30", Format.formatTime(day + 9 * hour + 30 * minute, utc))
    }

    @Test
    fun formatTime_noTime_isADash() {
        assertEquals("-", Format.formatTime(null, utc))
    }

    @Test
    fun formatForInput_isTheFormTimeFormat() {
        assertEquals("2000-01-01 09:30", Format.formatForInput(day + 9 * hour + 30 * minute, utc))
        assertEquals("", Format.formatForInput(null, utc))
    }

    @Test
    fun readTimes_readsBothTimes() {
        val times = ParticipantsManager.readTimes("2000-01-01 09:30", "2000-01-01 11:00", utc)

        assertEquals(day + 9 * hour + 30 * minute, times.first)
        assertEquals(day + 11 * hour, times.second)
        assertEquals(null, times.third)
    }

    @Test
    fun readTimes_blankTimesAreNone() {
        val times = ParticipantsManager.readTimes("", "  ", utc)

        assertEquals(null, times.first)
        assertEquals(null, times.second)
        assertEquals(null, times.third)
    }

    @Test
    fun readTimes_badCheckIn_saysSo() {
        val times = ParticipantsManager.readTimes("tomorrow", "", utc)

        assertEquals("Check in must look like 2026-10-24 10:30", times.third)
    }

    @Test
    fun readTimes_badCheckOut_saysSo() {
        val times = ParticipantsManager.readTimes("2000-01-01 09:30", "later", utc)

        assertEquals("Check out must look like 2026-10-24 10:30", times.third)
    }

    @Test
    fun readTimes_checkOutBeforeCheckIn_isNotAllowed() {
        val times = ParticipantsManager.readTimes("2000-01-01 11:00", "2000-01-01 09:30", utc)

        assertEquals("Check out can not be before check in", times.third)
    }

    @Test
    fun readTimes_checkOutAtCheckIn_isAllowed() {
        val times = ParticipantsManager.readTimes("2000-01-01 09:30", "2000-01-01 09:30", utc)

        assertEquals(null, times.third)
    }

    // percent

    @Test
    fun percent_roundsAndHandlesNothing() {
        assertEquals(33, EventStatistics.percent(1, 3))
        assertEquals(0, EventStatistics.percent(5, 0))
    }

    // summarize

    @Test
    fun summarize_nobody_isAllZero() {
        val stats = EventStatistics.summarize(emptyList(), 20, utc)

        assertEquals(0, stats.signUps)
        assertEquals(0, stats.memberSignUpPercent)
        assertEquals(0, stats.nonMemberSignUpPercent)
        assertEquals(0, stats.participants)
        assertEquals(0, stats.signUpsParticipatedPercent)
        assertEquals(0, stats.targetReachedPercent)
        assertTrue(stats.signUpsByCourse.isEmpty())
        assertEquals("-", stats.averageCheckIn)
        assertEquals("-", stats.averageCheckOut)
    }

    @Test
    fun summarize_signUpsAndMemberPercent() {
        val people = listOf(
            person("1", isClubMember = true),
            person("2"),
            person("3"),
            person("4")
        )

        val stats = EventStatistics.summarize(people, 0, utc)

        assertEquals(4, stats.signUps)
        assertEquals(25, stats.memberSignUpPercent)
        assertEquals(75, stats.nonMemberSignUpPercent)
    }

    @Test
    fun summarize_participantsCountOnlyThoseWhoAttended() {
        val people = listOf(
            person("1", attended = true, isClubMember = true),
            person("2", attended = true),
            person("3"),
            person("4")
        )

        val stats = EventStatistics.summarize(people, 4, utc)

        assertEquals(2, stats.participants)
        assertEquals(50, stats.memberParticipantPercent)
        assertEquals(50, stats.nonMemberParticipantPercent)
        assertEquals(50, stats.signUpsParticipatedPercent)
        assertEquals(50, stats.targetReachedPercent)
    }

    @Test
    fun summarize_targetReachedCanBeOver100() {
        val people = listOf(person("1", attended = true), person("2", attended = true), person("3", attended = true))

        val stats = EventStatistics.summarize(people, 2, utc)

        assertEquals(150, stats.targetReachedPercent)
    }

    @Test
    fun summarize_noTarget_hasNoTargetPercent() {
        val stats = EventStatistics.summarize(listOf(person("1", attended = true)), 0, utc)

        assertEquals(0, stats.targetReachedPercent)
    }

    @Test
    fun summarize_pieByCourse() {
        val people = listOf(
            person("1", course = "Computer Science"),
            person("2", course = "Computer Science"),
            person("3", course = "Mathematics"),
            person("4", course = " ")
        )

        val stats = EventStatistics.summarize(people, 0, utc)

        assertEquals(2, stats.signUpsByCourse["Computer Science"])
        assertEquals(1, stats.signUpsByCourse["Mathematics"])
        assertEquals(1, stats.signUpsByCourse[EventStatistics.OTHER_COURSE])
    }

    @Test
    fun summarize_participantPieLeavesOutThoseWhoDidNotAttend() {
        val people = listOf(person("1", course = "Computer Science", attended = true), person("2", course = "Mathematics"))

        val stats = EventStatistics.summarize(people, 0, utc)

        assertEquals(1, stats.participantsByCourse.size)
        assertEquals(1, stats.participantsByCourse["Computer Science"])
        assertFalse(stats.participantsByCourse.containsKey("Mathematics"))
    }

    @Test
    fun summarize_averageCheckInAndOut() {
        val people = listOf(
            person("1", attended = true, checkIn = day + 20 * hour, checkOut = day + 20 * hour + 30 * minute),
            person("2", attended = true, checkIn = day + 20 * hour + 20 * minute, checkOut = day + 21 * hour + 10 * minute)
        )

        val stats = EventStatistics.summarize(people, 0, utc)

        assertEquals("20:10", stats.averageCheckIn)
        assertEquals("20:50", stats.averageCheckOut)
    }

    // someone who signed up but never attended has no times to count
    @Test
    fun summarize_timesOfThoseWhoDidNotAttend_areIgnored() {
        val people = listOf(person("1", attended = false, checkIn = day + 8 * hour))

        val stats = EventStatistics.summarize(people, 0, utc)

        assertEquals("-", stats.averageCheckIn)
    }

    // averageTimeOfDay

    @Test
    fun averageTimeOfDay_ignoresWhichDayItIs() {
        val times = listOf(day + 10 * hour, day + 5 * 24 * hour + 12 * hour)

        assertEquals("11:00", EventStatistics.averageTime(times, utc))
    }

    @Test
    fun averageTimeOfDay_noTimes_isADash() {
        assertEquals("-", EventStatistics.averageTime(emptyList(), utc))
    }

    @Test
    fun averageTimeOfDay_padsHoursAndMinutes() {
        assertEquals("09:05", EventStatistics.averageTime(listOf(day + 9 * hour + 5 * minute), utc))
    }

    // byCourse

    @Test
    fun byCourse_countsEachCourseOnce() {
        val people = listOf(
            person("1", course = "Computer Science"),
            person("2", course = "Mathematics"),
            person("3", course = " Computer Science ")
        )

        assertEquals(mapOf("Computer Science" to 2, "Mathematics" to 1), EventStatistics.byCourse(people))
    }

    @Test
    fun byCourse_blankCourse_isCountedAsOther() {
        val people = listOf(person("1", course = ""), person("2", course = "   "))

        assertEquals(mapOf(EventStatistics.OTHER_COURSE to 2), EventStatistics.byCourse(people))
    }
}
