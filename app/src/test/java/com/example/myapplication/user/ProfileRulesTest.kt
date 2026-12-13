package com.example.myapplication.user

import java.util.Date
import com.example.myapplication.Role
import com.example.myapplication.clubs.Membership
import com.example.myapplication.clubs.MembershipRole
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.Participants
import com.example.myapplication.login.authentication.UserDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileRulesTest {

    private val now = 1_000_000L

    private val computerScience = Membership(uid = "user1", clubId = "club1", role = MembershipRole.COMMITTEE)
    private val writers = Membership(uid = "user1", clubId = "club4", role = MembershipRole.COMMITTEE)
    private val names = mapOf("club1" to "Computer Science Society", "club4" to "Writers Society")

    private val upcoming = Event(id = "event1", startTime = now + 10, endTime = now + 20)
    private val finished = Event(id = "event2", startTime = now - 20, endTime = now - 10)

    // profileInfo

    @Test
    fun profileInfo_everythingSaved_isShown() {
        val details = UserDetails("Jane Tan", "20512345", "116372189", 2L, 15L, 4L, "course1", "school1")

        val info = ProfileRules.profileInfo(details)

        assertEquals("Jane Tan", info.name)
        assertEquals("20512345", info.studentID)
        assertEquals("116372189", info.libraryNumber)
        assertEquals("2", info.year)
        assertEquals(15L, info.scpdPoints)
        assertEquals(4L, info.totalEvents)
    }

    @Test
    fun profileInfo_nothingSaved_showsDashes() {
        val details = UserDetails(null, null, null, null, 0L, 0L, null, null)

        val info = ProfileRules.profileInfo(details)

        assertEquals(ProfileRules.NOT_SAVED, info.name)
        assertEquals(ProfileRules.NOT_SAVED, info.studentID)
        assertEquals(ProfileRules.NOT_SAVED, info.libraryNumber)
        assertEquals(ProfileRules.NOT_SAVED, info.year)
        assertEquals(ProfileRules.NOT_SAVED, info.courseName)
        assertEquals(ProfileRules.NOT_SAVED, info.schoolName)
    }

    // registered and previously joined

    @Test
    fun isRegistered_signedUpAndNotEnded_isTrue() {
        val signUps = listOf(Participants(uid = "user1", eventId = "event1"))
        assertTrue(ProfileRules.isRegistered(signUps, upcoming, now))
    }

    @Test
    fun isRegistered_notSignedUp_isFalse() {
        assertFalse(ProfileRules.isRegistered(emptyList(), upcoming, now))
    }

    @Test
    fun isRegistered_eventEnded_isFalse() {
        val signUps = listOf(Participants(uid = "user1", eventId = "event2"))
        assertFalse(ProfileRules.isRegistered(signUps, finished, now))
    }

    @Test
    fun isPreviouslyJoined_attendedAndEnded_isTrue() {
        val signUps = listOf(Participants(uid = "user1", eventId = "event2", attended = true, checkIn = Date(1L), checkOut = Date(2L)))
        assertTrue(ProfileRules.isPreviouslyJoined(signUps, finished, now))
    }

    @Test
    fun isPreviouslyJoined_didNotAttend_isFalse() {
        val signUps = listOf(Participants(uid = "user1", eventId = "event2"))
        assertFalse(ProfileRules.isPreviouslyJoined(signUps, finished, now))
    }

    // club dropdown

    @Test
    fun clubOptions_showsNamesInTheSameOrder() {
        assertEquals(
            listOf("Computer Science Society", "Writers Society"),
            ProfileRules.clubOptions(listOf(computerScience, writers), names)
        )
    }

    @Test
    fun clubOptions_unknownName_showsTheId() {
        assertEquals(listOf("club4"), ProfileRules.clubOptions(listOf(writers), emptyMap()))
    }

    @Test
    fun selectedClubName_committeeClub_givesItsName() {
        assertEquals(
            "Writers Society",
            ProfileRules.selectedClubName(listOf(computerScience, writers), names, "club4")
        )
    }

    @Test
    fun selectedClubName_noClubOrAnotherClub_isNull() {
        assertNull(ProfileRules.selectedClubName(listOf(computerScience), names, null))
        assertNull(ProfileRules.selectedClubName(listOf(computerScience), names, "club4"))
    }

    // switching

    @Test
    fun mustPickClub_committeeOfTwoClubs_isTrue() {
        assertTrue(ProfileRules.mustPickClub(Role.COMMITTEE, listOf(computerScience, writers)))
    }

    @Test
    fun mustPickClub_oneClubOrSwitchingToStudent_isFalse() {
        assertFalse(ProfileRules.mustPickClub(Role.COMMITTEE, listOf(computerScience)))
        assertFalse(ProfileRules.mustPickClub(Role.STUDENT, listOf(computerScience, writers)))
    }

    @Test
    fun switchMessage_showsTheReasonOrAGeneralMessage() {
        assertEquals("This club is not active", ProfileRules.switchMessage("This club is not active"))
        assertEquals(ProfileRules.SWITCH_FAILED, ProfileRules.switchMessage(null))
    }

    // participationFor

    @Test
    fun participationFor_findsTheSignUpOfTheEvent() {
        val wanted = Participants(uid = "user1", eventId = "event1")
        val other = Participants(uid = "user1", eventId = "event2")

        assertEquals(wanted, ProfileRules.participationFor(listOf(other, wanted), upcoming))
    }

    @Test
    fun participationFor_noSignUp_isNull() {
        val other = Participants(uid = "user1", eventId = "event2")

        assertNull(ProfileRules.participationFor(listOf(other), upcoming))
    }
}
