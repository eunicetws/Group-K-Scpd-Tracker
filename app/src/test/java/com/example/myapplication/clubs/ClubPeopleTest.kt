package com.example.myapplication.clubs

import com.example.myapplication.Filter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ClubPeopleTest {

    private val alex = ClubMembers("u1", "Alex Tan", "20619586", MembershipRole.COMMITTEE)
    private val bernice = ClubMembers("u2", "bernice Song", "20595032", MembershipRole.COMMITTEE)
    private val lily = ClubMembers("u3", "Lily Johnson", "20617074", MembershipRole.MEMBER)
    private val everyone = listOf(alex, bernice, lily)

    // removeCommitteeError

    @Test
    fun removeCommitteeError_presidentCanNotBeRemoved() {
        val president = alex.copy(isPresident = true, position = "President")
        assertEquals("Make another committee member president first", MemberRules.removeCommitteeError(president))
    }

    @Test
    fun removeCommitteeError_otherCommitteeCanBeRemoved() {
        assertNull(MemberRules.removeCommitteeError(bernice))
    }

    // oldPresidentError

    @Test
    fun oldPresidentError_takenOffTheCommittee_needsNoPosition() {
        assertNull(MemberRules.oldPresidentError(false, ""))
    }

    @Test
    fun oldPresidentError_stayingNeedsAPosition() {
        assertEquals("Enter a position", MemberRules.oldPresidentError(true, "  "))
    }

    @Test
    fun oldPresidentError_stayingCanNotStillBePresident() {
        assertEquals("Pick a position other than President", MemberRules.oldPresidentError(true, "president"))
    }

    @Test
    fun oldPresidentError_stayingWithANewPosition_isAllowed() {
        assertNull(MemberRules.oldPresidentError(true, "Vice President"))
    }

    private fun uids(people: List<ClubMembers>): List<String> {
        val result = mutableListOf<String>()
        for (person in people) {
            result.add(person.uid)
        }
        return result
    }

    // ofRole

    @Test
    fun ofRole_keepsOnlyThatRole() {
        assertEquals(listOf("u1", "u2"), uids(MemberRules.ofRole(everyone, MembershipRole.COMMITTEE)))
        assertEquals(listOf("u3"), uids(MemberRules.ofRole(everyone, MembershipRole.MEMBER)))
    }

    @Test
    fun ofRole_withNobodyInTheRole_isEmpty() {
        assertTrue(MemberRules.ofRole(everyone, MembershipRole.ADMIN).isEmpty())
    }

    // withoutDuplicates

    // two membership rows for the same person and role would give the list the same key twice
    @Test
    fun withoutDuplicates_keepsOneRowForTheSamePersonAndRole() {
        val twice = listOf(alex, alex.copy(name = "Alex Tan again"), lily)

        val result = MemberRules.withoutDuplicates(twice)

        assertEquals(listOf("u1", "u3"), uids(result))
        assertEquals("Alex Tan", result[0].name)
    }

    // a second committee row with no position must not hide the position, whichever row comes first
    @Test
    fun withoutDuplicates_keepsTheRowWithAPosition() {
        val noPositionFirst = listOf(alex, alex.copy(position = "Treasurer"))
        val positionFirst = listOf(alex.copy(position = "Treasurer"), alex)

        assertEquals("Treasurer", MemberRules.withoutDuplicates(noPositionFirst)[0].position)
        assertEquals("Treasurer", MemberRules.withoutDuplicates(positionFirst)[0].position)
    }

    // a person who is committee and member keeps both rows
    @Test
    fun withoutDuplicates_keepsDifferentRolesOfOnePerson() {
        val bothRoles = listOf(alex, alex.copy(role = MembershipRole.MEMBER))

        assertEquals(2, MemberRules.withoutDuplicates(bothRoles).size)
    }

    // search

    @Test
    fun search_findsByName() {
        assertEquals(listOf("u1"), uids(Filter.search(everyone, "Alex") { person -> listOf(person.name, person.studentId) }))
    }

    @Test
    fun search_findsByStudentId() {
        assertEquals(listOf("u2"), uids(Filter.search(everyone, "20595") { person -> listOf(person.name, person.studentId) }))
    }

    @Test
    fun search_ignoresCapitalLetters() {
        assertEquals(listOf("u2"), uids(Filter.search(everyone, "BERNICE") { person -> listOf(person.name, person.studentId) }))
    }

    @Test
    fun search_ignoresSpacesAroundTheText() {
        assertEquals(listOf("u3"), uids(Filter.search(everyone, "  Lily  ") { person -> listOf(person.name, person.studentId) }))
    }

    @Test
    fun search_blankKeepsEveryone() {
        assertEquals(3, Filter.search(everyone, "") { person -> listOf(person.name, person.studentId) }.size)
        assertEquals(3, Filter.search(everyone, "   ") { person -> listOf(person.name, person.studentId) }.size)
    }

    @Test
    fun search_withNoMatch_isEmpty() {
        assertTrue(Filter.search(everyone, "zzz") { person -> listOf(person.name, person.studentId) }.isEmpty())
    }

    // sortedByName

    @Test
    fun sortedByName_ignoresCapitalLetters() {
        val sorted = Filter.sortByText(listOf(lily, bernice, alex), true) { person -> person.name }

        assertEquals(listOf("u1", "u2", "u3"), uids(sorted))
    }

    // positionLabel

    @Test
    fun positionLabel_namesEachRole() {
        assertEquals("Committee", MemberRules.positionLabel(MembershipRole.COMMITTEE))
        assertEquals("Member", MemberRules.positionLabel(MembershipRole.MEMBER))
        assertEquals("Admin", MemberRules.positionLabel(MembershipRole.ADMIN))
    }

    // positionText

    // the position saved in the membership, such as Treasurer
    @Test
    fun positionText_isThePositionSavedInTheMembership() {
        val treasurer = alex.copy(position = "Treasurer")

        assertEquals("Treasurer", MemberRules.positionText(treasurer))
    }

    @Test
    fun positionText_withoutAPosition_showsTheRole() {
        assertEquals("Committee", MemberRules.positionText(alex))
        assertEquals("Committee", MemberRules.positionText(alex.copy(position = "   ")))
    }

    @Test
    fun positionText_ignoresSpacesAroundThePosition() {
        assertEquals("Treasurer", MemberRules.positionText(alex.copy(position = "  Treasurer ")))
    }

    // hasRole

    @Test
    fun hasRole_trueForTheSamePersonAndRole() {
        assertTrue(MemberRules.hasRole(everyone, "u1", MembershipRole.COMMITTEE))
    }

    // someone can be a member and still be added to the committee
    @Test
    fun hasRole_falseForAnotherRoleOfTheSamePerson() {
        assertFalse(MemberRules.hasRole(everyone, "u3", MembershipRole.COMMITTEE))
    }

    @Test
    fun hasRole_falseForSomeoneNotInTheClub() {
        assertFalse(MemberRules.hasRole(everyone, "u9", MembershipRole.MEMBER))
    }

    // studentIdError

    @Test
    fun studentIdError_blankAsksForAnId() {
        assertEquals("Enter a student ID", MemberRules.studentIdError(""))
        assertEquals("Enter a student ID", MemberRules.studentIdError("   "))
    }

    @Test
    fun studentIdError_anIdHasNoError() {
        assertNull(MemberRules.studentIdError("20619586"))
    }

    // positionError

    @Test
    fun positionError_blankAsksForAPosition() {
        assertEquals("Enter a position", MemberRules.positionError(""))
        assertEquals("Enter a position", MemberRules.positionError("   "))
    }

    @Test
    fun positionError_aPositionHasNoError() {
        assertNull(MemberRules.positionError("Treasurer"))
        assertNull(MemberRules.positionError("  Vice President  "))
    }

    @Test
    fun positionError_atTheLimitIsAllowed() {
        assertNull(MemberRules.positionError("a".repeat(MemberRules.MAX_POSITION_LENGTH)))
    }

    @Test
    fun positionError_overTheLimitIsNotAllowed() {
        assertEquals(
            "The position can be at most ${MemberRules.MAX_POSITION_LENGTH} characters",
            MemberRules.positionError("a".repeat(MemberRules.MAX_POSITION_LENGTH + 1))
        )
    }

    // blockedUntil

    private val malaysia = TimeZone.getTimeZone("Asia/Kuala_Lumpur")

    // The time of a day in Malaysia, month starting at 1 for January
    private fun time(year: Int, month: Int, day: Int, hour: Int = 12): Long {
        val calendar = Calendar.getInstance(malaysia)
        calendar.clear()
        calendar.set(year, month - 1, day, hour, 0, 0)
        return calendar.timeInMillis
    }

    @Test
    fun blockedUntil_removedBeforeSeptember_isThisSeptember() {
        assertEquals(time(2027, 9, 1, 0), MemberRules.blockedUntil(time(2027, 3, 15), malaysia))
    }

    @Test
    fun blockedUntil_removedOnTheLastDayOfAugust_isTheNextDay() {
        assertEquals(time(2027, 9, 1, 0), MemberRules.blockedUntil(time(2027, 8, 31, 23), malaysia))
    }

    @Test
    fun blockedUntil_removedOnFirstSeptember_isNextYear() {
        assertEquals(time(2028, 9, 1, 0), MemberRules.blockedUntil(time(2027, 9, 1, 0), malaysia))
    }

    @Test
    fun blockedUntil_removedInDecember_isNextYear() {
        assertEquals(time(2027, 9, 1, 0), MemberRules.blockedUntil(time(2026, 12, 11), malaysia))
    }

    // isBlocked and blockedMessage

    @Test
    fun isBlocked_untilTheBlockEnds() {
        val until = time(2027, 9, 1, 0)
        assertTrue(MemberRules.isBlocked(until, time(2027, 8, 31, 23)))
        assertFalse(MemberRules.isBlocked(until, until))
        assertFalse(MemberRules.isBlocked(until, time(2027, 9, 2)))
    }

    @Test
    fun isBlocked_neverRemovedIsNotBlocked() {
        assertFalse(MemberRules.isBlocked(0L, time(2027, 1, 1)))
    }

    @Test
    fun blockedMessage_saysWhenTheyCanJoin() {
        assertEquals(
            "You were removed from this club and can join again from 1 September 2027",
            MemberRules.blockedMessage(time(2027, 9, 1, 0), malaysia)
        )
    }

    // president

    private val president = ClubMembers("p1", "Priya Nair", "20600001", MembershipRole.COMMITTEE, "President", isPresident = true)
    private val treasurer = ClubMembers("p2", "Tom Lee", "20600002", MembershipRole.COMMITTEE, "Treasurer")
    private val member = ClubMembers("p3", "Mei Wong", "20600003", MembershipRole.MEMBER)
    private val club = listOf(president, treasurer, member)

    @Test
    fun presidentOf_findsTheCommitteeMemberWhoIsPresident() {
        assertEquals("p1", MemberRules.presidentOf(club)?.uid)
    }

    @Test
    fun presidentOf_noPresidentYet() {
        assertNull(MemberRules.presidentOf(listOf(treasurer, member)))
    }

    // isPresident decides, the position text does not
    @Test
    fun isPresident_followsTheIsPresidentField() {
        assertTrue(MemberRules.isPresident(president.copy(position = "Head")))
        assertFalse(MemberRules.isPresident(treasurer.copy(position = "President")))
    }

    // A member row can not be president, only a committee row
    @Test
    fun isPresident_memberRowIsNot() {
        assertFalse(MemberRules.isPresident(member.copy(isPresident = true)))
    }

    @Test
    fun canManage_onlyThePresident() {
        assertTrue(MemberRules.canManage(club, "p1"))
        assertFalse(MemberRules.canManage(club, "p2"))
        assertFalse(MemberRules.canManage(club, "p3"))
    }

    @Test
    fun canManage_nobodyWhenLoggedOut() {
        assertFalse(MemberRules.canManage(club, null))
    }

    // The admin has to set a president first
    @Test
    fun canManage_nobodyWhenThereIsNoPresident() {
        assertFalse(MemberRules.canManage(listOf(treasurer, member), "p2"))
    }

    @Test
    fun positionError_presidentIsOnlyALabel() {
        // The text does not make anyone president, isPresident in Firebase does
        assertNull(MemberRules.positionError("President"))
        assertFalse(MemberRules.isPresident(treasurer.copy(position = "President")))
    }

    @Test
    fun positionError_vicePresidentIsAllowed() {
        assertNull(MemberRules.positionError("Vice President"))
    }

    // unblockDateText

    @Test
    fun unblockDateText_writesFirstSeptemberOfThatYear() {
        val zone = TimeZone.getTimeZone("UTC")
        val calendar = Calendar.getInstance(zone)
        calendar.clear()
        calendar.set(2027, Calendar.SEPTEMBER, 1)

        assertEquals("1 September 2027", MemberRules.unblockDateText(calendar.timeInMillis, zone))
    }
}
