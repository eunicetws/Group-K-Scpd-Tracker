package com.example.myapplication

import com.example.myapplication.memberships.Membership
import com.example.myapplication.memberships.MembershipManager
import com.example.myapplication.memberships.MembershipRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MembershipTest {

    private val cs = Membership(uid = "user1", clubId = "cs", role = MembershipRole.COMMITTEE)
    private val music = Membership(uid = "user1", clubId = "music", role = MembershipRole.COMMITTEE)

    @Test
    fun membershipId_isClubThenUserThenRole() {
        assertEquals("music_user1_MEMBER", MembershipManager.membershipId("music", "user1", MembershipRole.MEMBER))
        assertEquals("music_user1_COMMITTEE", MembershipManager.membershipId("music", "user1", MembershipRole.COMMITTEE))
        assertEquals("music_user1_ADMIN", MembershipManager.membershipId("music", "user1", MembershipRole.ADMIN))
    }

    @Test
    fun roleFromName_readsSavedRoles() {
        assertEquals(MembershipRole.ADMIN, MembershipManager.roleFromName("ADMIN"))
        assertNull(MembershipManager.roleFromName("OWNER"))
        assertNull(MembershipManager.roleFromName(null))
    }

    @Test
    fun committeeOfTheClub_isCommitteeOf() {
        assertTrue(MembershipManager.isCommitteeOf("music", listOf(cs, music)))
    }

    @Test
    fun committeeOfOtherClubsOnly_isNotCommitteeOf() {
        assertFalse(MembershipManager.isCommitteeOf("drama", listOf(cs, music)))
    }

    @Test
    fun noCommitteeClubs_isNotCommitteeOf() {
        assertFalse(MembershipManager.isCommitteeOf("music", emptyList()))
    }

    // a plain member of the club is not committee
    @Test
    fun memberOfTheClub_isNotCommitteeOf() {
        val member = Membership(uid = "user1", clubId = "music", role = MembershipRole.MEMBER)

        assertFalse(MembershipManager.isCommitteeOf("music", listOf(member)))
    }

    @Test
    fun noCommitteeClubs_picksNothing() {
        assertNull(MembershipManager.pickClub("music", emptyList()))
    }

    @Test
    fun lastClubStillCommittee_keepsIt() {
        assertEquals("music", MembershipManager.pickClub("music", listOf(cs, music)))
    }

    @Test
    fun lastClubNoLongerCommittee_picksFirst() {
        assertEquals("cs", MembershipManager.pickClub("drama", listOf(cs, music)))
    }

    @Test
    fun noLastClub_picksFirst() {
        assertEquals("cs", MembershipManager.pickClub(null, listOf(cs, music)))
    }
}
