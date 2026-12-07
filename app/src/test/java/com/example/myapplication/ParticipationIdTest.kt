package com.example.myapplication

import com.example.myapplication.participations.ParticipationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Some sign-ups have no eventId or uid field, so the ids are read from the document id
class ParticipationIdTest {

    @Test
    fun idsFromDocumentId_splitsEventAndUser() {
        val ids = ParticipationManager.idsFromDocumentId("event1_user1")

        assertEquals("event1", ids?.first)
        assertEquals("user1", ids?.second)
    }

    @Test
    fun idsFromDocumentId_readsBackWhatParticipationIdMade() {
        val id = ParticipationManager.participationId("abc123", "xyz789")

        val ids = ParticipationManager.idsFromDocumentId(id)

        assertEquals("abc123", ids?.first)
        assertEquals("xyz789", ids?.second)
    }

    // only the first underscore splits, so the rest stays together as the user id
    @Test
    fun idsFromDocumentId_keepsLaterUnderscoresInTheUserId() {
        val ids = ParticipationManager.idsFromDocumentId("event1_user_1")

        assertEquals("event1", ids?.first)
        assertEquals("user_1", ids?.second)
    }

    @Test
    fun idsFromDocumentId_withoutUnderscore_isNull() {
        assertNull(ParticipationManager.idsFromDocumentId("event1user1"))
    }

    @Test
    fun idsFromDocumentId_withNothingBeforeOrAfter_isNull() {
        assertNull(ParticipationManager.idsFromDocumentId("_user1"))
        assertNull(ParticipationManager.idsFromDocumentId("event1_"))
        assertNull(ParticipationManager.idsFromDocumentId(""))
    }
}
