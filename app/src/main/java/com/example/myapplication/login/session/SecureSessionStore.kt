package com.example.myapplication.login.session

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
    private const val KEY_ROLE_WAITING = "role_waiting"
    private const val KEY_ADMIN_UID = "verified_admin_uid"

    /**
     * Checks whether this user was confirmed as an admin on this phone before. It is only a hint for choosing which
     * app to show, and never gives admin rights: the server still checks every admin action.
     *
     * @param uid The logged-in user's id, or null if nobody is logged in.
     * @return True if the saved admin is this user.
     */
    fun wasAdmin(uid: String?): Boolean = uid != null && prefs?.getString(KEY_ADMIN_UID, null) == uid

    /**
     * Saves which user the server last confirmed as an admin, for wasAdmin.
     *
     * @param uid The admin's id, or null to forget the saved admin, for example when the user is not an admin.
     */
    fun saveAdminHint(uid: String?) {
        prefs?.edit {
            if (uid == null) remove(KEY_ADMIN_UID) else putString(KEY_ADMIN_UID, uid)
        }
    }

    private var prefs: SharedPreferences? = null

    /**
     * Opens the private file the session is kept in. Call it once, in MainActivity.onCreate, before anything else
     * here is used. The application context is used so no screen is held in memory.
     *
     * @param context Any context of the app.
     */
    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    /**
     * Saves the session id encrypted with the Keystore key. If it cannot be encrypted, nothing stale is kept: the
     * saved session is removed, so the user logs in again.
     *
     * @param sessionId The session id from the server.
     */
    fun save(sessionId: String) {
        val preferences = prefs ?: return // if init() was never called, there is nowhere to save

        try {
            val encryptedSessionId = KeystoreManager.encrypt(sessionId)
            preferences.edit { // change encrypted id
                putString(KEY_SESSION_ID, encryptedSessionId)
            }
        } catch (_: Exception) {
            clear() // remove any old id to remove keep stale data
        }
    }

    /**
     * Reads the saved session id. If it cannot be decrypted, the saved session is removed and the user counts as
     * logged out.
     *
     * @return The session id, or null if nothing readable is saved.
     */
    fun load(): String? {
        val encrypted = prefs?.getString(KEY_SESSION_ID, null)
            ?: return null // nothing saved

        val sessionId = KeystoreManager.decrypt(encrypted) // decrypt back to the session id
        if (sessionId == null) {
            clear() // unreadable, treat as logged out
        }
        return sessionId
    }

    /** Forgets the saved session id, role and club, for example when the user logs out. */
    fun clear() {
        val preferences = prefs ?: return

        preferences.edit {
            remove(KEY_SESSION_ID) // delete the saved id
            remove(KEY_ROLE)
            remove(KEY_CLUB_ID)
            remove(KEY_ROLE_WAITING)
            remove(KEY_ADMIN_UID)
        }
    }

    /**
     * Saves whether the role was switched without signal, so the server has not been told yet.
     *
     * @param waiting True until the server has made a session for the saved role.
     */
    fun saveRoleWaiting(waiting: Boolean) {
        val preferences = prefs ?: return
        preferences.edit {
            putBoolean(KEY_ROLE_WAITING, waiting)
        }
    }

    /**
     * Reads whether a role switch made without signal is still to be sent.
     *
     * @return True if the server has not been told about the saved role.
     */
    fun isRoleWaiting(): Boolean {
        return prefs?.getBoolean(KEY_ROLE_WAITING, false) ?: false
    }

    /**
     * Saves the role the user is acting as.
     *
     * @param role The role of the session.
     */
    fun saveRole(role: Role) {
        val preferences = prefs ?: return
        preferences.edit {
            putString(KEY_ROLE, role.name)
        }
    }

    /**
     * Saves the club a committee session is for.
     *
     * @param clubId The club id, or null for a student session, which removes the saved club.
     */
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

    /**
     * Reads the saved club.
     *
     * @return The club id, or null if none is saved.
     */
    fun loadClubId(): String? {
        val preferences = prefs ?: return null
        return preferences.getString(KEY_CLUB_ID, null)
    }

    /**
     * Reads the saved role.
     *
     * @return The role, or null if none is saved or it is not one the app knows.
     */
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