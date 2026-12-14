package com.example.myapplication.clubs.properties

import com.example.myapplication.Filter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClubRulesTest {

    private val music = Club(id = "music", name = "Music Society", category = "Art and Wellness")
    private val badminton = Club(id = "badminton", name = "badminton Club", category = "Sports")
    private val chess = Club(id = "chess", name = "Chess Club", category = "Academic")

    private fun ids(clubs: List<Club>): List<String> {
        val result = mutableListOf<String>()
        for (club in clubs) {
            result.add(club.id)
        }
        return result
    }

    // filtering and sorting clubs

    @Test
    fun name_matchesIgnoringCase() {
        assertTrue(ClubRules.matchesName(music, "music"))
        assertTrue(ClubRules.matchesName(music, "  "))
        assertFalse(ClubRules.matchesName(music, "chess"))
    }

    @Test
    fun joinedClub_isJoined() {
        assertTrue(ClubRules.isJoined(music, setOf("music")))
        assertFalse(ClubRules.isJoined(chess, setOf("music")))
        assertFalse(ClubRules.isJoined(music, emptySet()))
    }

    @Test
    fun categories_keepOnlyTicked() {
        assertTrue(ClubRules.isInCategories(music, emptySet()))
        assertTrue(ClubRules.isInCategories(badminton, setOf("Sports")))
        assertFalse(ClubRules.isInCategories(music, setOf("Sports")))
    }

    @Test
    fun popularity_mostMembersFirst() {
        val counts = mapOf("music" to 40, "badminton" to 90)
        assertEquals(listOf("badminton", "music", "chess"), ids(Filter.sortByNumber(listOf(music, badminton, chess), true) { club -> counts.getOrElse(club.id) { 0 } }))
        assertEquals(listOf("chess", "music", "badminton"), ids(Filter.sortByNumber(listOf(music, badminton, chess), false) { club -> counts.getOrElse(club.id) { 0 } }))
    }

    @Test
    fun alphabetical_ignoresCapitals() {
        assertEquals(listOf("badminton", "chess", "music"), ids(Filter.sortByText(listOf(music, badminton, chess), true) { club -> club.name }))
        assertEquals(listOf("music", "chess", "badminton"), ids(Filter.sortByText(listOf(music, badminton, chess), false) { club -> club.name }))
    }

    // isBase64

    @Test
    fun isBase64_encodedText_isTrue() {
        assertTrue(ClubRules.isBase64("aGVsbG8="))
        assertTrue(ClubRules.isBase64("YWJjZA=="))
    }

    @Test
    fun isBase64_emptyOrWrongLengthOrWrongLetters_isFalse() {
        assertFalse(ClubRules.isBase64(""))
        assertFalse(ClubRules.isBase64("abc"))
        assertFalse(ClubRules.isBase64("https://example.com/logo.png"))
        assertFalse(ClubRules.isBase64("ab!="))
    }

    @Test
    fun withStatus_keepsOnlyActiveOrOnlyInactiveClubs() {
        val chess = Club(id = "club_1", name = "Chess")
        val music = Club(id = "club_2", name = "Music")
        val flags = mapOf("club_1" to true, "club_2" to false)

        assertEquals(listOf("club_1"), ids(ClubRules.withStatus(listOf(chess, music), flags, showActive = true)))
        assertEquals(listOf("club_2"), ids(ClubRules.withStatus(listOf(chess, music), flags, showActive = false)))
    }

    @Test
    fun withStatus_clubWithNoActiveField_isInactive() {
        val chess = Club(id = "club_1", name = "Chess")

        assertTrue(ClubRules.withStatus(listOf(chess), emptyMap(), showActive = true).isEmpty())
        assertEquals(listOf("club_1"), ids(ClubRules.withStatus(listOf(chess), emptyMap(), showActive = false)))
    }

    @Test
    fun nextClubId_isTheHighestNumberPlusOne() {
        assertEquals("club_4", ClubRules.nextClubId(listOf("club_1", "club_3", "club_2")))
    }

    @Test
    fun nextClubId_noClubs_startsAtOne() {
        assertEquals("club_1", ClubRules.nextClubId(emptyList()))
    }

    @Test
    fun nextClubId_idsWithoutANumber_areLeftOut() {
        assertEquals("club_3", ClubRules.nextClubId(listOf("music", "club_2", "club_x")))
    }

    @Test
    fun nextClubId_comparesNumbersNotText() {
        assertEquals("club_11", ClubRules.nextClubId(listOf("club_10", "club_9")))
    }

    @Test
    fun newClubError_needsAName() {
        assertEquals("Enter the club name", ClubRules.newClubError("  ", "About us", ""))
    }

    @Test
    fun newClubError_nameTooLong_isNotAllowed() {
        assertEquals(
            "The club name can be at most ${ClubRules.MAX_NAME_LENGTH} characters",
            ClubRules.newClubError("a".repeat(ClubRules.MAX_NAME_LENGTH + 1), "", "")
        )
    }

    @Test
    fun newClubError_validClub_hasNoError() {
        assertEquals(null, ClubRules.newClubError("Chess Club", "We play chess", "aGVsbG8="))
    }

    @Test
    fun newClubError_checksTheDescriptionToo() {
        assertEquals(
            "The description can be at most ${ClubRules.MAX_DESCRIPTION_LENGTH} characters",
            ClubRules.newClubError("Chess Club", "a".repeat(ClubRules.MAX_DESCRIPTION_LENGTH + 1), "")
        )
    }
}
