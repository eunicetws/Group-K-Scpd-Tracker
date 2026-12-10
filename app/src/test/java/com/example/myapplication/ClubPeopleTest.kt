package com.example.myapplication

import com.example.myapplication.memberships.ClubPeopleRules
import com.example.myapplication.memberships.ClubPerson
import com.example.myapplication.memberships.MembershipRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClubPeopleTest {

    private val alex = ClubPerson("u1", "Alex Tan", "20619586", MembershipRole.COMMITTEE)
    private val bernice = ClubPerson("u2", "bernice Song", "20595032", MembershipRole.COMMITTEE)
    private val lily = ClubPerson("u3", "Lily Johnson", "20617074", MembershipRole.MEMBER)
    private val everyone = listOf(alex, bernice, lily)

    private fun uids(people: List<ClubPerson>): List<String> {
        val result = mutableListOf<String>()
        for (person in people) {
            result.add(person.uid)
        }
        return result
    }

    // ---------- ofRole ----------

    @Test
    fun ofRole_keepsOnlyThatRole() {
        assertEquals(listOf("u1", "u2"), uids(ClubPeopleRules.ofRole(everyone, MembershipRole.COMMITTEE)))
        assertEquals(listOf("u3"), uids(ClubPeopleRules.ofRole(everyone, MembershipRole.MEMBER)))
    }

    @Test
    fun ofRole_withNobodyInTheRole_isEmpty() {
        assertTrue(ClubPeopleRules.ofRole(everyone, MembershipRole.ADMIN).isEmpty())
    }

    // ---------- withoutDuplicates ----------

    // two membership rows for the same person and role would give the list the same key twice
    @Test
    fun withoutDuplicates_keepsOneRowForTheSamePersonAndRole() {
        val twice = listOf(alex, alex.copy(name = "Alex Tan again"), lily)

        val result = ClubPeopleRules.withoutDuplicates(twice)

        assertEquals(listOf("u1", "u3"), uids(result))
        assertEquals("Alex Tan", result[0].name)
    }

    // a person who is committee and member keeps both rows
    @Test
    fun withoutDuplicates_keepsDifferentRolesOfOnePerson() {
        val bothRoles = listOf(alex, alex.copy(role = MembershipRole.MEMBER))

        assertEquals(2, ClubPeopleRules.withoutDuplicates(bothRoles).size)
    }

    // ---------- search ----------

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

    // ---------- sortedByName ----------

    @Test
    fun sortedByName_ignoresCapitalLetters() {
        val sorted = Filter.sortByText(listOf(lily, bernice, alex), true) { person -> person.name }

        assertEquals(listOf("u1", "u2", "u3"), uids(sorted))
    }

    // ---------- positionLabel ----------

    @Test
    fun positionLabel_namesEachRole() {
        assertEquals("Committee", ClubPeopleRules.positionLabel(MembershipRole.COMMITTEE))
        assertEquals("Member", ClubPeopleRules.positionLabel(MembershipRole.MEMBER))
        assertEquals("Admin", ClubPeopleRules.positionLabel(MembershipRole.ADMIN))
    }

    // ---------- positionText ----------

    // the position saved in the membership, such as Treasurer
    @Test
    fun positionText_isThePositionSavedInTheMembership() {
        val treasurer = alex.copy(position = "Treasurer")

        assertEquals("Treasurer", ClubPeopleRules.positionText(treasurer))
    }

    @Test
    fun positionText_withoutAPosition_showsTheRole() {
        assertEquals("Committee", ClubPeopleRules.positionText(alex))
        assertEquals("Committee", ClubPeopleRules.positionText(alex.copy(position = "   ")))
    }

    @Test
    fun positionText_ignoresSpacesAroundThePosition() {
        assertEquals("Treasurer", ClubPeopleRules.positionText(alex.copy(position = "  Treasurer ")))
    }

    // ---------- hasRole ----------

    @Test
    fun hasRole_trueForTheSamePersonAndRole() {
        assertTrue(ClubPeopleRules.hasRole(everyone, "u1", MembershipRole.COMMITTEE))
    }

    // someone can be a member and still be added to the committee
    @Test
    fun hasRole_falseForAnotherRoleOfTheSamePerson() {
        assertFalse(ClubPeopleRules.hasRole(everyone, "u3", MembershipRole.COMMITTEE))
    }

    @Test
    fun hasRole_falseForSomeoneNotInTheClub() {
        assertFalse(ClubPeopleRules.hasRole(everyone, "u9", MembershipRole.MEMBER))
    }

    // ---------- studentIdError ----------

    @Test
    fun studentIdError_blankAsksForAnId() {
        assertEquals("Enter a student ID", ClubPeopleRules.studentIdError(""))
        assertEquals("Enter a student ID", ClubPeopleRules.studentIdError("   "))
    }

    @Test
    fun studentIdError_anIdHasNoError() {
        assertNull(ClubPeopleRules.studentIdError("20619586"))
    }
}
