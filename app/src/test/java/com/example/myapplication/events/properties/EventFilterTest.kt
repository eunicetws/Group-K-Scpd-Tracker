package com.example.myapplication.events.properties

import com.example.myapplication.Filter
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class EventFilterTest {

    private val music = Event(id = "1", clubId = "music", bookedCount = 40, createdAt = Date(2000L))
    private val sports = Event(id = "2", clubId = "sports", bookedCount = 90, createdAt = Date(3000L))
    private val drama = Event(id = "3", clubId = "drama", bookedCount = 10, createdAt = Date(1000L))
    private val old = Event(id = "4", clubId = "music", bookedCount = 50, createdAt = null)

    private fun ids(events: List<Event>): List<String> {
        val result = mutableListOf<String>()
        for (event in events) {
            result.add(event.id)
        }
        return result
    }

    // club and category filters

    @Test
    fun noClubsPicked_keepsEveryEvent() {
        assertTrue(EventRules.isFromClubs(music, emptySet()))
    }

    @Test
    fun pickedClub_keepsOnlyItsEvents() {
        assertTrue(EventRules.isFromClubs(music, setOf("music", "drama")))
        assertFalse(EventRules.isFromClubs(sports, setOf("music", "drama")))
    }

    @Test
    fun joinedClub_isFromJoinedClubs() {
        assertTrue(EventRules.isFromJoinedClubs(music, setOf("music")))
        assertFalse(EventRules.isFromJoinedClubs(sports, setOf("music")))
    }

    @Test
    fun noJoinedClubs_keepsNoEvents() {
        assertFalse(EventRules.isFromJoinedClubs(music, emptySet()))
    }

    @Test
    fun noCategoriesPicked_keepsEveryEvent() {
        assertTrue(EventRules.isInCategories(music, emptyMap(), emptySet()))
    }

    @Test
    fun pickedCategory_keepsOnlyClubsInIt() {
        val categories = mapOf("music" to "Art and Wellness", "sports" to "Sports")
        assertTrue(EventRules.isInCategories(sports, categories, setOf("Sports")))
        assertFalse(EventRules.isInCategories(music, categories, setOf("Sports")))
    }

    @Test
    fun clubWithNoCategory_isLeftOutWhenCategoriesPicked() {
        val categories = mapOf("music" to "Art and Wellness")
        assertFalse(EventRules.isInCategories(drama, categories, setOf("Art and Wellness")))
    }

    // sorting

    @Test
    fun popularity_mostFirst() {
        assertEquals(listOf("2", "4", "1", "3"), ids(Filter.sortByNumber(listOf(music, sports, drama, old), true) { event -> event.bookedCount }))
    }

    @Test
    fun popularity_leastFirst() {
        assertEquals(listOf("3", "1", "4", "2"), ids(Filter.sortByNumber(listOf(music, sports, drama, old), false) { event -> event.bookedCount }))
    }

    @Test
    fun recent_newestFirst_undatedLast() {
        assertEquals(listOf("2", "1", "3", "4"), ids(EventRules.sortByRecent(listOf(music, old, sports, drama), true)))
    }

    @Test
    fun recent_oldestFirst_undatedStillLast() {
        assertEquals(listOf("3", "1", "2", "4"), ids(EventRules.sortByRecent(listOf(music, old, sports, drama), false)))
    }
}
