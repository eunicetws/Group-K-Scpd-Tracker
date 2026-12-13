/*
 * Login: the checks and messages for logging in, signing up and signing out.
 * No Firebase in this file, so it can be unit tested. AuthManager and the login page use these.
 */
package com.example.myapplication.login.authentication

/**
 * The rules and messages of logging in.
 *
 * @property MISSING_CREDENTIALS Shown when the email or the password is empty.
 * @property WRONG_CREDENTIALS Shown when Firebase refuses the email and password.
 * @property LOGIN_FAILED Shown when a login fails and nothing says why.
 * @property NAME_REQUIRED Shown when an account is made without a name.
 */
object LoginRules {

    const val MISSING_CREDENTIALS = "Enter your email and password"
    const val WRONG_CREDENTIALS = "Incorrect Email or Password"
    const val LOGIN_FAILED = "Login failed"
    const val NAME_REQUIRED = "Name is required"

    /**
     * Checks what was typed on the login page before Firebase is asked.
     *
     * @param email The email that was typed. Spaces only count as empty.
     * @param password The password that was typed. It is not trimmed, because spaces can be part of a password.
     * @return The message to show, or null if both can be sent to Firebase.
     */
    fun credentialsError(email: String, password: String): String? {
        if (email.isBlank() || password.isEmpty()) {
            return MISSING_CREDENTIALS
        }
        return null
    }

    /**
     * Checks the name of a new account.
     *
     * @param name The name that was typed.
     * @return The message to show, or null if the name can be used.
     */
    fun nameError(name: String): String? {
        if (name.isBlank()) {
            return NAME_REQUIRED
        }
        return null
    }

    /**
     * Gets the message to show for a login that failed.
     *
     * @param error The reason from the login, or null if none was given.
     * @return The reason, or a general message when there is none.
     */
    fun failureMessage(error: String?): String {
        if (error == null) {
            return LOGIN_FAILED
        }
        return error
    }

    /**
     * Decides whether to sign out of Firebase after the session was ended on the server. The end of a session can
     * come back late, after someone else has logged in, and that person must not be signed out.
     *
     * @param currentUid The user signed in to Firebase now, or null if nobody is.
     * @param uidAtLogOut The user who pressed log out.
     * @return True only if the user signed in now is the one who logged out.
     */
    fun shouldSignOut(currentUid: String?, uidAtLogOut: String?): Boolean {
        if (currentUid == null) {
            return false
        }
        return currentUid == uidAtLogOut
    }
}
