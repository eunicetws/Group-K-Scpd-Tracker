/*
 * Login: what a session is and how the server's replies about it are read.
 * No Firebase in this file, so it can be unit tested. SessionApi sends the requests and uses these to read the replies.
 */
package com.example.myapplication.login.session.properties

import com.example.myapplication.Role

/**
 * Whether the server accepted the saved session.
 *
 * VALID       - The server accepted it.
 * INVALID     - The server refused it, so the user has to log in again.
 * UNREACHABLE - The server could not be reached, so the saved session is kept and the user stays logged in.
 */
enum class SessionCheck {
    VALID,
    INVALID,
    UNREACHABLE
}

/**
 * The answer to checking a saved session with the server.
 *
 * @property check Whether the server accepted the session.
 * @property newSessionId The session id to save instead, set when the server rotated the session (every 7 days).
 * @property role The role the session was made for, or null if the server did not say.
 * @property clubId The club a committee session is for, or null for a student or if the server did not say.
 */
data class ValidateResult(
    val check: SessionCheck,
    val newSessionId: String? = null,
    val role: Role? = null,
    val clubId: String? = null
)

/**
 * A short-lived (30 minutes) access token. It is kept in memory only and never saved to the phone.
 *
 * @property token The token.
 * @property expiresAtMillis When the token stops working, in milliseconds.
 */
data class AccessToken(val token: String, val expiresAtMillis: Long)

/**
 * Reads the replies of the session cloud functions in functions/index.js. The names below must match the names the
 * functions reply with.
 *
 * @property SESSION_ID The new session's id, in the reply of createSession.
 * @property NEW_SESSION_ID The replacement session id, in the reply of validateSession when the server rotated the
 * session.
 * @property CLUB_ID The club of a committee session. A student session has none.
 * @property ROLE The role of the session.
 * @property ACCESS_TOKEN The access token, in the reply of getAccessToken.
 * @property ACCESS_EXPIRES_AT When the access token expires, in milliseconds.
 */
object SessionRules {

    const val SESSION_ID = "sessionId"
    const val NEW_SESSION_ID = "newSessionId"
    const val CLUB_ID = "clubId"
    const val ROLE = "role"
    const val ACCESS_TOKEN = "accessToken"
    const val ACCESS_EXPIRES_AT = "accessExpiresAt"

    /**
     * Decides what a failed validateSession call means for the saved session.
     *
     * @param codeName The name of the Firebase Functions error code, for example PERMISSION_DENIED, or null if the
     * failure was not a Firebase Functions error.
     * @return INVALID if the server refused the session, so the user has to log in again. UNREACHABLE for anything
     * else, such as a timeout or no network, so the user stays logged in.
     */
    fun sessionCheckFor(codeName: String?): SessionCheck {
        if (codeName == "PERMISSION_DENIED") {
            return SessionCheck.INVALID
        }
        if (codeName == "UNAUTHENTICATED") {
            return SessionCheck.INVALID
        }
        if (codeName == "INVALID_ARGUMENT") {
            return SessionCheck.INVALID
        }
        return SessionCheck.UNREACHABLE
    }

    /**
     * Reads the role of a session from a reply.
     *
     * @param data The reply from the server.
     * @return The role, or null if the reply has no role or one the app does not know.
     */
    fun readRole(data: Any?): Role? {
        val text = readText(data, ROLE)
        for (role in Role.entries) {
            if (role.name == text) {
                return role
            }
        }
        return null
    }

    /**
     * Reads the access token from the reply of getAccessToken.
     *
     * @param data The reply from the server.
     * @return The token with when it expires, or null if the token or its expiry is missing or not the right kind.
     */
    fun readAccessToken(data: Any?): AccessToken? {
        val token = readText(data, ACCESS_TOKEN) ?: return null
        if (data !is Map<*, *>) {
            return null
        }
        val expires = data[ACCESS_EXPIRES_AT]
        if (expires !is Number) {
            return null
        }
        return AccessToken(token, expires.toLong())
    }

    /**
     * Reads one piece of text from a reply, for example the new session's id or the club of a committee session.
     *
     * @param data The reply from the server.
     * @param key The name of the value, one of the constants of this object such as SESSION_ID.
     * @return The text, or null if the reply is not a map, the value is missing, not text, or blank.
     */
    fun readText(data: Any?, key: String): String? {
        if (data !is Map<*, *>) {
            return null
        }
        val value = data[key]
        if (value !is String) {
            return null
        }
        if (value.isBlank()) {
            return null
        }
        return value
    }
}
