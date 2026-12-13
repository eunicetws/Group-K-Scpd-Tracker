package com.example.myapplication.login.session

import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KeystoreManagerTest {

    @After
    fun tearDown() {
        KeystoreManager.deleteKey()
    }

    // encrypt and decrypt

    @Test
    fun encryptThenDecrypt_givesTheSameText() {
        val encrypted = KeystoreManager.encrypt("session-abc-123")
        assertEquals("session-abc-123", KeystoreManager.decrypt(encrypted))
    }

    @Test
    fun encryptedText_isNotThePlainText() {
        val encrypted = KeystoreManager.encrypt("session-abc-123")
        assertNotEquals("session-abc-123", encrypted)
    }

    @Test
    fun sameTextTwice_givesDifferentResults() {
        val first = KeystoreManager.encrypt("session-abc-123")
        val second = KeystoreManager.encrypt("session-abc-123")
        assertNotEquals(first, second)
        assertEquals("session-abc-123", KeystoreManager.decrypt(first))
        assertEquals("session-abc-123", KeystoreManager.decrypt(second))
    }

    // text that can not be decrypted

    @Test
    fun rubbishText_isNull() {
        assertNull(KeystoreManager.decrypt("not base64"))
    }

    @Test
    fun tooShortText_isNull() {
        val shortText = Base64.encodeToString(ByteArray(12), Base64.NO_WRAP)
        assertNull(KeystoreManager.decrypt(shortText))
    }

    @Test
    fun changedByte_isNull() {
        val encrypted = KeystoreManager.encrypt("session-abc-123")
        val bytes = Base64.decode(encrypted, Base64.NO_WRAP)
        val lastIndex = bytes.size - 1
        bytes[lastIndex] = (bytes[lastIndex].toInt() xor 1).toByte()
        val changed = Base64.encodeToString(bytes, Base64.NO_WRAP)
        assertNull(KeystoreManager.decrypt(changed))
    }

    @Test
    fun afterDeleteKey_oldTextIsNull() {
        val encrypted = KeystoreManager.encrypt("session-abc-123")
        KeystoreManager.deleteKey()
        assertNull(KeystoreManager.decrypt(encrypted))
    }
}
