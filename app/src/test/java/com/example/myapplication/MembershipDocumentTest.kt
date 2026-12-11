package com.example.myapplication

import com.example.myapplication.clubs.Membership
import com.example.myapplication.clubs.MembershipManager
import com.example.myapplication.clubs.MembershipRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// A membership is found from its fields, and from its document id when a field is missing
class MembershipDocumentTest {

    private val uid = "2zdU5kOBZMNmLInsHbvzgfgaPB82"

    // ---------- the fields are all there ----------

    @Test
    fun allFields_areUsedAsTheyAre() {
        val membership = MembershipManager.membershipFromDocument(
            documentId = "club4_" + uid + "_COMMITTEE",
            uidField = uid,
            clubIdField = "club4",
            roleField = "COMMITTEE"
        )

        assertEquals(Membership(uid, "club4", MembershipRole.COMMITTEE), membership)
    }

    // ---------- a field is missing, so the document id is used ----------

    @Test
    fun noFields_areReadFromTheDocumentId() {
        val membership = MembershipManager.membershipFromDocument(
            documentId = "club4_" + uid + "_COMMITTEE",
            uidField = null,
            clubIdField = null,
            roleField = null
        )

        assertEquals(Membership(uid, "club4", MembershipRole.COMMITTEE), membership)
    }

    @Test
    fun missingUid_isReadFromTheDocumentId() {
        val membership = MembershipManager.membershipFromDocument(
            documentId = "club4_" + uid + "_MEMBER",
            uidField = null,
            clubIdField = "club4",
            roleField = "MEMBER"
        )

        assertEquals(uid, membership?.uid)
    }

    @Test
    fun missingRole_isReadFromTheDocumentId() {
        val membership = MembershipManager.membershipFromDocument(
            documentId = "club4_" + uid + "_COMMITTEE",
            uidField = uid,
            clubIdField = "club4",
            roleField = null
        )

        assertEquals(MembershipRole.COMMITTEE, membership?.role)
    }

    @Test
    fun blankField_isReadFromTheDocumentId() {
        val membership = MembershipManager.membershipFromDocument(
            documentId = "club4_" + uid + "_MEMBER",
            uidField = "  ",
            clubIdField = "",
            roleField = " "
        )

        assertEquals(Membership(uid, "club4", MembershipRole.MEMBER), membership)
    }

    // a field that is there wins over the id
    @Test
    fun fieldThatIsThere_winsOverTheDocumentId() {
        val membership = MembershipManager.membershipFromDocument(
            documentId = "club4_olduid_MEMBER",
            uidField = uid,
            clubIdField = "club4",
            roleField = "COMMITTEE"
        )

        assertEquals(Membership(uid, "club4", MembershipRole.COMMITTEE), membership)
    }

    // club ids can hold underscores, a known club id says where it ends
    @Test
    fun knownClubIdWithUnderscore_endsWhereItIs() {
        val membership = MembershipManager.membershipFromDocument(
            documentId = "computer_science_" + uid + "_COMMITTEE",
            uidField = null,
            clubIdField = null,
            roleField = null,
            knownClubId = "computer_science"
        )

        assertEquals(Membership(uid, "computer_science", MembershipRole.COMMITTEE), membership)
    }

    // ---------- not enough to know who it is ----------

    @Test
    fun documentIdOfAnotherForm_withNoFields_isNull() {
        assertNull(MembershipManager.membershipFromDocument("randomAutoId", null, null, null))
    }

    @Test
    fun unknownRoleEverywhere_isNull() {
        assertNull(MembershipManager.membershipFromDocument("club4_" + uid + "_OWNER", uid, "club4", "OWNER"))
    }

    // ---------- the position ----------

    @Test
    fun positionField_isRead() {
        val membership = MembershipManager.membershipFromDocument(
            documentId = "club4_" + uid + "_COMMITTEE",
            uidField = uid,
            clubIdField = "club4",
            roleField = "COMMITTEE",
            positionField = "Treasurer"
        )

        assertEquals("Treasurer", membership?.position)
    }

    @Test
    fun noPositionField_givesABlankPosition() {
        val membership = MembershipManager.membershipFromDocument(
            documentId = "club4_" + uid + "_MEMBER",
            uidField = uid,
            clubIdField = "club4",
            roleField = "MEMBER"
        )

        assertEquals("", membership?.position)
    }

    @Test
    fun positionWithSpacesAround_isTrimmed() {
        val membership = MembershipManager.membershipFromDocument(
            documentId = "club4_" + uid + "_COMMITTEE",
            uidField = null,
            clubIdField = null,
            roleField = null,
            positionField = "  Treasurer  "
        )

        assertEquals("Treasurer", membership?.position)
    }

    // ---------- roleFromName ----------

    @Test
    fun roleFromName_ignoresCapitalLettersAndSpaces() {
        assertEquals(MembershipRole.COMMITTEE, MembershipManager.roleFromName("committee"))
        assertEquals(MembershipRole.MEMBER, MembershipManager.roleFromName(" Member "))
    }

    // isPresident true makes them president, a missing field means not president
    @Test
    fun isPresidentField_isRead() {
        val president = MembershipManager.membershipFromDocument(
            documentId = "club4_u1_COMMITTEE",
            uidField = "u1",
            clubIdField = "club4",
            roleField = "COMMITTEE",
            positionField = "President",
            presidentField = true
        )
        val notSaved = MembershipManager.membershipFromDocument(
            documentId = "club4_u2_COMMITTEE",
            uidField = "u2",
            clubIdField = "club4",
            roleField = "COMMITTEE"
        )

        assertEquals(true, president?.isPresident)
        assertEquals(false, notSaved?.isPresident)
    }
}
