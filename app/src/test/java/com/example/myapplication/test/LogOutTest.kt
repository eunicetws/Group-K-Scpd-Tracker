package com.example.myapplication.test

import com.example.myapplication.login.AuthManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogOutTest {

    @Test
    fun sameUser_signsOut() {
        assertTrue(AuthManager.shouldSignOut("abcde-123456789", "abcde-123456789"))
    }

    @Test
    fun differentUserLoggedIn_doesNotSignOut() {
        assertFalse(AuthManager.shouldSignOut("abcde-123456780", "abcde-123456789"))
    }

    @Test
    fun nobodyLoggedIn_doesNotSignOut() {
        assertFalse(AuthManager.shouldSignOut(null, "abcde-123456789"))
    }

    @Test
    fun nobodyLoggedInEitherTime_doesNotSignOut() {
        assertFalse(AuthManager.shouldSignOut(null, null))
    }
}
