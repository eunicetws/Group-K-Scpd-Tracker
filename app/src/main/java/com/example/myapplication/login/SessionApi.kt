package com.example.myapplication.login

import com.example.myapplication.Role
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import java.util.concurrent.TimeUnit

/** Whether the server accepted the saved session. */
enum class SessionCheck {
    VALID,
    INVALID,
    UNREACHABLE
}

/** Answer from validateSession. [newSessionId] is set when the server rotated the session (every 7 days). */
data class ValidateResult(val check: SessionCheck, val newSessionId: String? = null, val role: Role? = null, val clubId: String? = null)

/** Short-lived (30 min) access token. Kept in memory only, never saved to disk. */
data class AccessToken(val token: String, val expiresAtMillis: Long)

/** Thin client for the session cloud functions in functions/index.js. */
object SessionApi {

    private const val REGION = "us-central1" // must match REGION in functions/index.js
    private const val TIMEOUT_SECONDS = 10L // don't leave the UI waiting on a bad connection

    private val functions: FirebaseFunctions
        get() = FirebaseFunctions.getInstance(REGION)

    private fun callable(name: String) =
        functions.getHttpsCallable(name).withTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)

    /** Asks the server for a new session. Returns the session id, or an error message. */
    fun create(role: Role, clubId: String?, result: (sessionId: String?, clubId: String?, error: String?) -> Unit) {
        val data = hashMapOf<String, Any>("role" to role.name)
        if (clubId != null) {
            data["clubId"] = clubId
        }
        callable("createSession")
            .call(data)
            .addOnSuccessListener { response ->
                val id = readSessionId(response.getData())
                if (id == null) {
                    result(null, null, "Could not start session")
                } else {
                    result(id, readClubId(response.getData()), null)
                }
            }
            .addOnFailureListener { e ->
                // Server messages like "This club is not active" are safe to show
                var message = "Could not start session. Check your connection."
                if (e is FirebaseFunctionsException &&
                    e.code == FirebaseFunctionsException.Code.PERMISSION_DENIED &&
                    e.message != null
                ) {
                    message = e.message!!
                }
                result(null, null, message)
            }
    }

    /** Checks the session id with the server. May return a rotated session id to save. */
    fun validate(sessionId: String, result: (ValidateResult) -> Unit) {
        callable("validateSession")
            .call(mapOf("sessionId" to sessionId))
            .addOnSuccessListener { response ->
                val data = response.getData()
                result(ValidateResult(SessionCheck.VALID, readRotatedId(data), readRole(data), readClubId(data)))
            }
            .addOnFailureListener { e ->
                var codeName: String? = null
                if (e is FirebaseFunctionsException) {
                    codeName = e.code.name
                }
                result(ValidateResult(sessionCheckFor(codeName)))
            }
    }

    /** Trades a valid session id for a 30-minute access token. Null if it couldn't be obtained. */
    fun getAccessToken(sessionId: String, result: (AccessToken?) -> Unit) {
        callable("getAccessToken")
            .call(mapOf("sessionId" to sessionId))
            .addOnSuccessListener { response ->
                result(readAccessToken(response.getData()))
            }
            .addOnFailureListener { result(null) }
    }

    /** Tells the server to kill this session. [done] runs whether it worked or not. */
    fun revoke(sessionId: String, done: () -> Unit) {
        callable("revokeSession")
            .call(mapOf("sessionId" to sessionId))
            .addOnCompleteListener { done() }
    }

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

    fun readSessionId(data: Any?): String? {
        return readText(data, "sessionId")
    }

    fun readRotatedId(data: Any?): String? {
        return readText(data, "newSessionId")
    }

    fun readClubId(data: Any?): String? {
        return readText(data, "clubId")
    }

    fun readRole(data: Any?): Role? {
        val text = readText(data, "role")
        for (role in Role.entries) {
            if (role.name == text) {
                return role
            }
        }
        return null
    }

    fun readAccessToken(data: Any?): AccessToken? {
        val token = readText(data, "accessToken")
        if (token == null) {
            return null
        }
        if (data !is Map<*, *>) {
            return null
        }
        val expires = data["accessExpiresAt"]
        if (expires !is Number) {
            return null
        }
        return AccessToken(token, expires.toLong())
    }

    private fun readText(data: Any?, key: String): String? {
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
