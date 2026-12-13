package com.example.myapplication.login.session.properties

import com.example.myapplication.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SessionRulesTest {

    // sessionCheckFor

    @Test
    fun permissionDenied_isInvalid() {
        assertEquals(SessionCheck.INVALID, SessionRules.sessionCheckFor("PERMISSION_DENIED"))
    }

    @Test
    fun unauthenticated_isInvalid() {
        assertEquals(SessionCheck.INVALID, SessionRules.sessionCheckFor("UNAUTHENTICATED"))
    }

    @Test
    fun invalidArgument_isInvalid() {
        assertEquals(SessionCheck.INVALID, SessionRules.sessionCheckFor("INVALID_ARGUMENT"))
    }

    @Test
    fun timeout_isUnreachable() {
        assertEquals(SessionCheck.UNREACHABLE, SessionRules.sessionCheckFor("DEADLINE_EXCEEDED"))
    }

    @Test
    fun noNetwork_isUnreachable() {
        assertEquals(SessionCheck.UNREACHABLE, SessionRules.sessionCheckFor("UNAVAILABLE"))
    }

    @Test
    fun serverError_isUnreachable() {
        assertEquals(SessionCheck.UNREACHABLE, SessionRules.sessionCheckFor("INTERNAL"))
    }

    @Test
    fun noCode_isUnreachable() {
        assertEquals(SessionCheck.UNREACHABLE, SessionRules.sessionCheckFor(null))
    }

    // readText

    @Test
    fun sessionId_isRead() {
        assertEquals("abc123", SessionRules.readText(mapOf("sessionId" to "abc123"), SessionRules.SESSION_ID))
    }

    @Test
    fun blankSessionId_isNull() {
        assertNull(SessionRules.readText(mapOf("sessionId" to "  "), SessionRules.SESSION_ID))
    }

    @Test
    fun missingSessionId_isNull() {
        assertNull(SessionRules.readText(mapOf("other" to "abc123"), SessionRules.SESSION_ID))
    }

    @Test
    fun sessionIdNotText_isNull() {
        assertNull(SessionRules.readText(mapOf("sessionId" to 42), SessionRules.SESSION_ID))
    }

    @Test
    fun replyNotAMap_isNull() {
        assertNull(SessionRules.readText("abc123", SessionRules.SESSION_ID))
        assertNull(SessionRules.readText(null, SessionRules.SESSION_ID))
    }

    @Test
    fun clubId_isRead() {
        assertEquals("music", SessionRules.readText(mapOf("clubId" to "music"), SessionRules.CLUB_ID))
    }

    @Test
    fun noClubId_isNull() {
        assertNull(SessionRules.readText(mapOf("clubId" to null), SessionRules.CLUB_ID))
    }

    // readRole

    @Test
    fun studentRole_isRead() {
        assertEquals(Role.STUDENT, SessionRules.readRole(mapOf("role" to "STUDENT")))
    }

    @Test
    fun committeeRole_isRead() {
        assertEquals(Role.COMMITTEE, SessionRules.readRole(mapOf("role" to "COMMITTEE")))
    }

    @Test
    fun missingRole_isNull() {
        assertNull(SessionRules.readRole(mapOf("clubId" to "club1")))
    }

    @Test
    fun unknownRole_isNull() {
        assertNull(SessionRules.readRole(mapOf("role" to "ADMIN")))
    }

    // readText for a rotated session

    @Test
    fun rotatedId_isRead() {
        assertEquals("new456", SessionRules.readText(mapOf("newSessionId" to "new456"), SessionRules.NEW_SESSION_ID))
    }

    @Test
    fun noRotatedId_isNull() {
        assertNull(SessionRules.readText(mapOf("valid" to true), SessionRules.NEW_SESSION_ID))
    }

    // readAccessToken

    @Test
    fun accessToken_isRead() {
        val token = SessionRules.readAccessToken(mapOf("accessToken" to "token1", "accessExpiresAt" to 1800000L))
        assertNotNull(token)
        if (token != null) {
            assertEquals("token1", token.token)
            assertEquals(1800000L, token.expiresAtMillis)
        }
    }

    @Test
    fun accessTokenWithIntExpiry_isRead() {
        val token = SessionRules.readAccessToken(mapOf("accessToken" to "token1", "accessExpiresAt" to 1800))
        assertNotNull(token)
        if (token != null) {
            assertEquals(1800L, token.expiresAtMillis)
        }
    }

    @Test
    fun accessTokenWithoutExpiry_isNull() {
        assertNull(SessionRules.readAccessToken(mapOf("accessToken" to "token1")))
    }

    @Test
    fun expiryWithoutAccessToken_isNull() {
        assertNull(SessionRules.readAccessToken(mapOf("accessExpiresAt" to 1800000L)))
    }

    @Test
    fun expiryNotANumber_isNull() {
        assertNull(SessionRules.readAccessToken(mapOf("accessToken" to "token1", "accessExpiresAt" to "soon")))
    }
}
