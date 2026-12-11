package com.example.myapplication

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myapplication.login.session.KeystoreManager
import com.example.myapplication.login.session.SecureSessionStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SecureSessionStoreTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        SecureSessionStore.init(context)
        SecureSessionStore.clear()
    }

    @After
    fun tearDown() {
        SecureSessionStore.clear()
    }

    private fun savedText(): String? {
        val preferences = context.getSharedPreferences("secure_session", Context.MODE_PRIVATE)
        return preferences.getString("session_id", null)
    }

    @Test
    fun nothingSaved_loadIsNull() {
        assertNull(SecureSessionStore.load())
    }

    @Test
    fun saveThenLoad_givesTheSameId() {
        SecureSessionStore.save("session-abc-123")
        assertEquals("session-abc-123", SecureSessionStore.load())
    }

    @Test
    fun savedId_isNotStoredAsPlainText() {
        SecureSessionStore.save("session-abc-123")
        assertNotEquals("session-abc-123", savedText())
    }

    @Test
    fun saveTwice_keepsTheNewest() {
        SecureSessionStore.save("session-old")
        SecureSessionStore.save("session-new")
        assertEquals("session-new", SecureSessionStore.load())
    }

    @Test
    fun afterClear_loadIsNull() {
        SecureSessionStore.save("session-abc-123")
        SecureSessionStore.clear()
        assertNull(SecureSessionStore.load())
    }

    @Test
    fun corruptSavedValue_isNullAndRemoved() {
        val preferences = context.getSharedPreferences("secure_session", Context.MODE_PRIVATE)
        preferences.edit().putString("session_id", "corrupt").commit()
        assertNull(SecureSessionStore.load())
        assertNull(savedText())
    }

    @Test
    fun afterKeyDeleted_loadIsNull() {
        SecureSessionStore.save("session-abc-123")
        KeystoreManager.deleteKey()
        assertNull(SecureSessionStore.load())
        assertNull(savedText())
    }
}
