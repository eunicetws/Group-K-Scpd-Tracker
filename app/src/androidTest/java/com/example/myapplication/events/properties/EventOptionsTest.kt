package com.example.myapplication.events.properties

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EventOptionsTest {

    // fromJson

    @Test
    fun fromJson_readsTheThreeLists() {
        val options = EventOptions.fromJson(
            """{"venues":["Hall A"],"categories":["Sports","Arts"],"activityTypes":["Workshop"]}"""
        )

        assertEquals(listOf("Hall A"), options.venues)
        assertEquals(listOf("Sports", "Arts"), options.categories)
        assertEquals(listOf("Workshop"), options.activityTypes)
    }

    @Test
    fun fromJson_missingList_isEmpty() {
        val options = EventOptions.fromJson("""{"venues":["Hall A"]}""")

        assertTrue(options.categories.isEmpty())
        assertTrue(options.activityTypes.isEmpty())
    }
}
