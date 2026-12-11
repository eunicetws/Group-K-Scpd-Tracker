package com.example.myapplication.login.authentication.properties

import com.example.myapplication.login.authentication.LoginRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginRulesTest {

    // ---------- credentialsError ----------

    @Test
    fun credentialsError_emailAndPasswordTyped_hasNoError() {
        assertNull(LoginRules.credentialsError("student@notts.edu.my", "A1234567890."))
    }

    @Test
    fun credentialsError_emptyEmail_asksForBoth() {
        assertEquals(LoginRules.MISSING_CREDENTIALS, LoginRules.credentialsError("", "A1234567890."))
    }

    @Test
    fun credentialsError_emailOfOnlySpaces_countsAsEmpty() {
        assertEquals(LoginRules.MISSING_CREDENTIALS, LoginRules.credentialsError("   ", "A1234567890."))
    }

    @Test
    fun credentialsError_emptyPassword_asksForBoth() {
        assertEquals(LoginRules.MISSING_CREDENTIALS, LoginRules.credentialsError("student@notts.edu.my", ""))
    }

    @Test
    fun credentialsError_passwordOfOnlySpaces_isNotEmpty() {
        // Spaces can be part of a password, so only a really empty password is refused
        assertNull(LoginRules.credentialsError("student@notts.edu.my", "   "))
    }

    // ---------- nameError ----------

    @Test
    fun nameError_nameTyped_hasNoError() {
        assertNull(LoginRules.nameError("Alex Tan"))
    }

    @Test
    fun nameError_emptyOrOnlySpaces_isRequired() {
        assertEquals(LoginRules.NAME_REQUIRED, LoginRules.nameError(""))
        assertEquals(LoginRules.NAME_REQUIRED, LoginRules.nameError("   "))
    }

    // ---------- failureMessage ----------

    @Test
    fun failureMessage_withAReason_showsTheReason() {
        assertEquals("This club is not active", LoginRules.failureMessage("This club is not active"))
    }

    @Test
    fun failureMessage_withoutAReason_showsAGeneralMessage() {
        assertEquals(LoginRules.LOGIN_FAILED, LoginRules.failureMessage(null))
    }

    // ---------- shouldSignOut ----------

    @Test
    fun shouldSignOut_sameUser_signsOut() {
        assertTrue(LoginRules.shouldSignOut("abcde-123456789", "abcde-123456789"))
    }

    @Test
    fun shouldSignOut_differentUserLoggedIn_doesNotSignOut() {
        assertFalse(LoginRules.shouldSignOut("abcde-123456780", "abcde-123456789"))
    }

    @Test
    fun shouldSignOut_nobodyLoggedIn_doesNotSignOut() {
        assertFalse(LoginRules.shouldSignOut(null, "abcde-123456789"))
    }

    @Test
    fun shouldSignOut_nobodyLoggedInEitherTime_doesNotSignOut() {
        assertFalse(LoginRules.shouldSignOut(null, null))
    }
}
