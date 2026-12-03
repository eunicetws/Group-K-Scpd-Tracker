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
data class ValidateResult(val check: SessionCheck, val newSessionId: String? = null)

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
    fun create(role: Role, result: (sessionId: String?, error: String?) -> Unit) {
        callable("createSession")
            .call(mapOf("role" to role.name))
            .addOnSuccessListener { response ->
                val data = response.getData() as? Map<*, *>
                val id = data?.get("sessionId") as? String
                if (id.isNullOrBlank()) {
                    result(null, "Could not start session")
                } else {
                    result(id, null)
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
                result(null, message)
            }
    }

    /** Checks the session id with the server. May return a rotated session id to save. */
    fun validate(sessionId: String, result: (ValidateResult) -> Unit) {
        callable("validateSession")
            .call(mapOf("sessionId" to sessionId))
            .addOnSuccessListener { response ->
                val data = response.getData() as? Map<*, *>
                val rotated = data?.get("newSessionId") as? String

                if (rotated.isNullOrBlank()) {
                    result(ValidateResult(SessionCheck.VALID, null))
                } else {
                    result(ValidateResult(SessionCheck.VALID, rotated))
                }
            }
            .addOnFailureListener { e ->
                val code = (e as? FirebaseFunctionsException)?.code

                val check = when (code) {
                    FirebaseFunctionsException.Code.PERMISSION_DENIED,
                    FirebaseFunctionsException.Code.UNAUTHENTICATED,
                    FirebaseFunctionsException.Code.INVALID_ARGUMENT -> SessionCheck.INVALID
                    else -> SessionCheck.UNREACHABLE // network, timeout, server error
                }
                result(ValidateResult(check))
            }
    }

    /** Trades a valid session id for a 30-minute access token. Null if it couldn't be obtained. */
    fun getAccessToken(sessionId: String, result: (AccessToken?) -> Unit) {
        callable("getAccessToken")
            .call(mapOf("sessionId" to sessionId))
            .addOnSuccessListener { response ->
                val data = response.getData() as? Map<*, *>
                val token = data?.get("accessToken") as? String
                val expires = (data?.get("accessExpiresAt") as? Number)?.toLong()

                if (token != null && expires != null) {
                    result(AccessToken(token, expires))
                } else {
                    result(null)
                }
            }
            .addOnFailureListener { result(null) }
    }

    /** Tells the server to kill this session. [done] runs whether it worked or not. */
    fun revoke(sessionId: String, done: () -> Unit) {
        callable("revokeSession")
            .call(mapOf("sessionId" to sessionId))
            .addOnCompleteListener { done() }
    }
}
