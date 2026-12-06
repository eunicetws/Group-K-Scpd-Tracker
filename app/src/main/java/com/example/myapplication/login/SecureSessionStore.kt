package com.example.myapplication.login

import android.content.Context // needed to open SharedPreferences
import android.content.SharedPreferences // small key/value storage on the device
import androidx.core.content.edit
import com.example.myapplication.Role

/**
 * Keeps the session id on the phone in [KeystoreManager]; Uid checked on server.
 * Call [init] once (MainActivity.onCreate) before using it.
 */
object SecureSessionStore { // one shared store for the whole app

    private const val PREFS_NAME = "secure_session" // file name
    private const val KEY_SESSION_ID = "session_id" // entry that holds the encrypted session id
    private const val KEY_ROLE = "role"
    private const val KEY_CLUB_ID = "club_id"

    private var prefs: SharedPreferences? = null

    fun init(context: Context) { // initiate private file as applicationContext to avoid leaking anything
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    fun save(sessionId: String) {
        val preferences = prefs ?: return // if init() was never called, there is nowhere to save

        try {
            val encryptedSessionId = KeystoreManager.encrypt(sessionId)
            preferences.edit { // change encrypted id
                putString(KEY_SESSION_ID, encryptedSessionId)
            }
        } catch (e: Exception) {
            clear() // remove any old id to remove keep stale data
        }
    }

    fun load(): String? {
        val encrypted = prefs?.getString(KEY_SESSION_ID, null)
            ?: return null // nothing saved

        val sessionId = KeystoreManager.decrypt(encrypted) // decrypt back to the session id
        if (sessionId == null) {
            clear() // unreadable, treat as logged out
        }
        return sessionId
    }

    fun clear() {
        val preferences = prefs ?: return

        preferences.edit {
            remove(KEY_SESSION_ID) // delete the saved id
            remove(KEY_ROLE)
            remove(KEY_CLUB_ID)
        }
    }

    fun saveRole(role: Role) {
        val preferences = prefs ?: return
        preferences.edit {
            putString(KEY_ROLE, role.name)
        }
    }

    fun saveClubId(clubId: String?) {
        val preferences = prefs ?: return
        preferences.edit {
            if (clubId == null) {
                remove(KEY_CLUB_ID)
            } else {
                putString(KEY_CLUB_ID, clubId)
            }
        }
    }

    fun loadClubId(): String? {
        val preferences = prefs ?: return null
        return preferences.getString(KEY_CLUB_ID, null)
    }

    fun loadRole(): Role? {
        val preferences = prefs ?: return null
        val saved = preferences.getString(KEY_ROLE, null)
        for (role in Role.entries) {
            if (role.name == saved) {
                return role
            }
        }
        return null
    }
}
