package com.example.myapplication.clubs.properties

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// The details a committee member edits on the club page
class ClubDetailsRulesTest {

    private val logoMessage = "The logo must be an image or a link starting with http:// or https://"

    // "Hello" as base64, standing in for a picked image
    private val base64Image = "SGVsbG8="

    // logo link

    @Test
    fun descriptionAndHttpsLogo_areAllowed() {
        assertNull(ClubRules.detailsError("We play music", "https://example.com/logo.png"))
    }

    @Test
    fun httpLogo_isAllowed() {
        assertNull(ClubRules.detailsError("We play music", "http://example.com/logo.png"))
    }

    // a blank logo takes the logo away
    @Test
    fun blankLogo_isAllowed() {
        assertNull(ClubRules.detailsError("We play music", ""))
        assertNull(ClubRules.detailsError("We play music", "   "))
    }

    @Test
    fun logoWithSpacesAround_isAllowed() {
        assertNull(ClubRules.detailsError("We play music", "  https://example.com/logo.png  "))
    }

    @Test
    fun logoThatIsNotALink_isNotAllowed() {
        assertEquals(logoMessage, ClubRules.detailsError("We play music", "logo.png"))
        assertEquals(logoMessage, ClubRules.detailsError("We play music", "ftp://example.com/logo.png"))
    }

    // a picked image is saved as base64
    @Test
    fun base64ImageLogo_isAllowed() {
        assertNull(ClubRules.detailsError("We play music", base64Image))
        assertNull(ClubRules.detailsError("We play music", "  $base64Image  "))
    }

    @Test
    fun brokenBase64Logo_isNotAllowed() {
        // wrong length
        assertEquals(logoMessage, ClubRules.detailsError("We play music", "SGVsbG8"))
        // a character base64 does not use
        assertEquals(logoMessage, ClubRules.detailsError("We play music", "SGVs*G8="))
        // = in the middle
        assertEquals(logoMessage, ClubRules.detailsError("We play music", "SG=sbG8="))
    }

    // description length

    @Test
    fun blankDescription_isAllowed() {
        assertNull(ClubRules.detailsError("", ""))
    }

    @Test
    fun descriptionAtTheLimit_isAllowed() {
        val description = "a".repeat(ClubRules.MAX_DESCRIPTION_LENGTH)

        assertNull(ClubRules.detailsError(description, ""))
    }

    @Test
    fun descriptionOverTheLimit_isNotAllowed() {
        val description = "a".repeat(ClubRules.MAX_DESCRIPTION_LENGTH + 1)

        assertEquals(
            "The description can be at most ${ClubRules.MAX_DESCRIPTION_LENGTH} characters",
            ClubRules.detailsError(description, "")
        )
    }

    // spaces at the ends are not saved, so they do not count
    @Test
    fun spacesAroundALongDescription_doNotCount() {
        val description = "  " + "a".repeat(ClubRules.MAX_DESCRIPTION_LENGTH) + "  "

        assertNull(ClubRules.detailsError(description, ""))
    }
}
