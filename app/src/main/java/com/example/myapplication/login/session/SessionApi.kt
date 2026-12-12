package com.example.myapplication.login.session

import com.example.myapplication.Role
import com.example.myapplication.login.session.properties.AccessToken
import com.example.myapplication.login.session.properties.SessionCheck
import com.example.myapplication.login.session.properties.SessionRules
import com.example.myapplication.login.session.properties.ValidateResult
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import java.util.concurrent.TimeUnit

/**
 * Calls the session cloud functions in functions/index.js. It only sends the requests, SessionRules reads the replies.
 *
 * @property REGION Where the functions run, it must match REGION in functions/index.js.
 * @property TIMEOUT_SECONDS How long to wait for the server, so the screen is not left waiting on a bad connection.
 */
object SessionApi {

    private const val REGION = "us-central1"
    private const val TIMEOUT_SECONDS = 10L

    private val functions: FirebaseFunctions
        get() = FirebaseFunctions.getInstance(REGION)

    /**
     * Gets one of the cloud functions, set to give up after TIMEOUT_SECONDS.
     *
     * @param name The name of the function in functions/index.js.
     * @return The function ready to be called.
     */
    private fun callable(name: String) =
        functions.getHttpsCallable(name).withTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)

    /**
     * Asks the server for a new session. For a committee session the server checks that the user is on the
     * committee of the club and that the club is active.
     *
     * @param role The role the session is for.
     * @param clubId The club for a committee session, or null to let the server choose the user's first active club
     * (a student session has no club).
     * @param result Called with the new session id, the club the server chose and null, or null, null and the
     * message to show.
     */
    fun create(role: Role, clubId: String?, result: (sessionId: String?, clubId: String?, error: String?) -> Unit) {
        val data = hashMapOf<String, Any>("role" to role.name)
        if (clubId != null) {
            data["clubId"] = clubId
        }
        callable("createSession")
            .call(data)
            .addOnSuccessListener { response ->
                val id = SessionRules.readText(response.getData(), SessionRules.SESSION_ID)
                if (id == null) {
                    result(null, null, "Could not start session")
                } else {
                    result(id, SessionRules.readText(response.getData(), SessionRules.CLUB_ID), null)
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

    /**
     * Checks a saved session with the server.
     *
     * @param sessionId The saved session id.
     * @param result Called with whether the server accepted it, and when it did, the role, the club and a new session
     * id to save if the server rotated it.
     */
    fun validate(sessionId: String, result: (ValidateResult) -> Unit) {
        callable("validateSession")
            .call(mapOf("sessionId" to sessionId))
            .addOnSuccessListener { response ->
                val data = response.getData()
                result(
                    ValidateResult(
                        SessionCheck.VALID,
                        SessionRules.readText(data, SessionRules.NEW_SESSION_ID),
                        SessionRules.readRole(data),
                        SessionRules.readText(data, SessionRules.CLUB_ID)
                    )
                )
            }
            .addOnFailureListener { e ->
                var codeName: String? = null
                if (e is FirebaseFunctionsException) {
                    codeName = e.code.name
                }
                result(ValidateResult(SessionRules.sessionCheckFor(codeName)))
            }
    }

    /**
     * Trades a valid session id for a 30-minute access token.
     *
     * @param sessionId The saved session id.
     * @param result Called with the token, or null if it could not be obtained.
     */
    fun getAccessToken(sessionId: String, result: (AccessToken?) -> Unit) {
        callable("getAccessToken")
            .call(mapOf("sessionId" to sessionId))
            .addOnSuccessListener { response ->
                result(SessionRules.readAccessToken(response.getData()))
            }
            .addOnFailureListener { result(null) }
    }

    /**
     * Tells the server to end a session.
     *
     * @param sessionId The session id to end.
     * @param done Called when the request finishes, whether it worked or not.
     */
    fun revoke(sessionId: String, done: () -> Unit) {
        callable("revokeSession")
            .call(mapOf("sessionId" to sessionId))
            .addOnCompleteListener { done() }
    }
}
