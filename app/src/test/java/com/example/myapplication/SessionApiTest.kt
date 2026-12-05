package com.example.myapplication

import com.example.myapplication.login.SessionApi
import com.example.myapplication.login.SessionCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SessionApiTest {

    @Test
    fun permissionDenied_isInvalid() {
        assertEquals(SessionCheck.INVALID, SessionApi.sessionCheckFor("PERMISSION_DENIED"))
    }

    @Test
    fun unauthenticated_isInvalid() {
        assertEquals(SessionCheck.INVALID, SessionApi.sessionCheckFor("UNAUTHENTICATED"))
    }

    @Test
    fun invalidArgument_isInvalid() {
        assertEquals(SessionCheck.INVALID, SessionApi.sessionCheckFor("INVALID_ARGUMENT"))
    }

    @Test
    fun timeout_isUnreachable() {
        assertEquals(SessionCheck.UNREACHABLE, SessionApi.sessionCheckFor("DEADLINE_EXCEEDED"))
    }

    @Test
    fun noNetwork_isUnreachable() {
        assertEquals(SessionCheck.UNREACHABLE, SessionApi.sessionCheckFor("UNAVAILABLE"))
    }

    @Test
    fun serverError_isUnreachable() {
        assertEquals(SessionCheck.UNREACHABLE, SessionApi.sessionCheckFor("INTERNAL"))
    }

    @Test
    fun noCode_isUnreachable() {
        assertEquals(SessionCheck.UNREACHABLE, SessionApi.sessionCheckFor(null))
    }

    @Test
    fun sessionId_isRead() {
        assertEquals("abc123", SessionApi.readSessionId(mapOf("sessionId" to "abc123")))
    }

    @Test
    fun blankSessionId_isNull() {
        assertNull(SessionApi.readSessionId(mapOf("sessionId" to "  ")))
    }

    @Test
    fun missingSessionId_isNull() {
        assertNull(SessionApi.readSessionId(mapOf("other" to "abc123")))
    }

    @Test
    fun sessionIdNotText_isNull() {
        assertNull(SessionApi.readSessionId(mapOf("sessionId" to 42)))
    }

    @Test
    fun replyNotAMap_isNull() {
        assertNull(SessionApi.readSessionId("abc123"))
        assertNull(SessionApi.readSessionId(null))
    }

    @Test
    fun clubId_isRead() {
        assertEquals("music", SessionApi.readClubId(mapOf("clubId" to "music")))
    }

    @Test
    fun noClubId_isNull() {
        assertNull(SessionApi.readClubId(mapOf("clubId" to null)))
    }

    @Test
    fun studentRole_isRead() {
        assertEquals(Role.STUDENT, SessionApi.readRole(mapOf("role" to "STUDENT")))
    }

    @Test
    fun committeeRole_isRead() {
        assertEquals(Role.COMMITTEE, SessionApi.readRole(mapOf("role" to "COMMITTEE")))
    }

    @Test
    fun missingRole_isNull() {
        assertNull(SessionApi.readRole(mapOf("clubId" to "club1")))
    }

    @Test
    fun unknownRole_isNull() {
        assertNull(SessionApi.readRole(mapOf("role" to "ADMIN")))
    }

    @Test
    fun rotatedId_isRead() {
        assertEquals("new456", SessionApi.readRotatedId(mapOf("newSessionId" to "new456")))
    }

    @Test
    fun noRotatedId_isNull() {
        assertNull(SessionApi.readRotatedId(mapOf("valid" to true)))
    }

    @Test
    fun accessToken_isRead() {
        val token = SessionApi.readAccessToken(mapOf("accessToken" to "token1", "accessExpiresAt" to 1800000L))
        assertNotNull(token)
        if (token != null) {
            assertEquals("token1", token.token)
            assertEquals(1800000L, token.expiresAtMillis)
        }
    }

    @Test
    fun accessTokenWithIntExpiry_isRead() {
        val token = SessionApi.readAccessToken(mapOf("accessToken" to "token1", "accessExpiresAt" to 1800))
        assertNotNull(token)
        if (token != null) {
            assertEquals(1800L, token.expiresAtMillis)
        }
    }

    @Test
    fun accessTokenWithoutExpiry_isNull() {
        assertNull(SessionApi.readAccessToken(mapOf("accessToken" to "token1")))
    }

    @Test
    fun expiryWithoutAccessToken_isNull() {
        assertNull(SessionApi.readAccessToken(mapOf("accessExpiresAt" to 1800000L)))
    }

    @Test
    fun expiryNotANumber_isNull() {
        assertNull(SessionApi.readAccessToken(mapOf("accessToken" to "token1", "accessExpiresAt" to "soon")))
    }
}
