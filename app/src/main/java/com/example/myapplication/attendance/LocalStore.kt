/*
 * What the app keeps on the phone for attendance and offline use: QR codes, unsent scans and offline pages.
 * Every value is encrypted with a key in the Android Keystore.
 */
package com.example.myapplication.attendance

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.myapplication.login.session.KeystoreManager

/**
 * Small encrypted storage, by name.
 *
 * @property CODES Start of the names of saved QR codes, removed on log out.
 * @property PENDING Start of the names of unsent scans, kept on log out so attendance is not lost.
 * @property OFFLINE Start of the names of the offline pages, removed on log out.
 */
object LocalStore {

    const val CODES = "codes_"
    const val PENDING = "pending_"
    const val OFFLINE = "offline_"

    private var preferences: SharedPreferences? = null

    /**
     * Opens the storage. Call it before anything else here is used.
     *
     * @param context Any context of the app.
     */
    fun init(context: Context) {
        if (preferences == null) {
            preferences = context.applicationContext.getSharedPreferences("local_store", Context.MODE_PRIVATE)
        }
    }

    /**
     * Saves a value encrypted.
     *
     * @param name The name to save it under.
     * @param value The text.
     */
    fun save(name: String, value: String) {
        try {
            val encrypted = KeystoreManager.encrypt(value)
            preferences?.edit { putString(name, encrypted) }
        } catch (e: Exception) {
            print("Error: $e")
        }
    }

    /**
     * Reads a saved value.
     *
     * @param name The name it was saved under.
     * @return The text, or null if there is none or it can not be decrypted.
     */
    fun load(name: String): String? {
        val encrypted = preferences?.getString(name, null) ?: return null
        return KeystoreManager.decrypt(encrypted)
    }

    /**
     * Removes a saved value.
     *
     * @param name The name it was saved under.
     */
    fun remove(name: String) {
        preferences?.edit { remove(name) }
    }

    /** Removes the QR codes and offline pages when the user logs out. Unsent scans stay for the next login. */
    fun clearForLogout() {
        val store = preferences ?: return
        val names = store.all.keys.filter { it.startsWith(CODES) || it.startsWith(OFFLINE) }
        store.edit {
            for (name in names) {
                remove(name)
            }
        }
    }
}
