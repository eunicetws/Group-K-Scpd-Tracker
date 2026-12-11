/*
 * Debug builds only: opens EventsPage on its own with a sample event, for trying it out.
 */
package com.example.myapplication.ui.events.test

import com.example.myapplication.ui.events.student.EventsPage
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.ui.theme.MyApplicationTheme

class EventsTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MyApplicationTheme {
                EventsPage(
                    listOf(Event("1", "c", "Chess Night", venue = "Hall A", capacity = 40, status = EventStatus.APPROVED))
                )
            }
        }
    }
}