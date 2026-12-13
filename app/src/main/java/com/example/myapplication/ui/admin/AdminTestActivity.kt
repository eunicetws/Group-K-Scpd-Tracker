
package com.example.myapplication.ui.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventStatus

// Temporary testing config
class AdminTestActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {

                val mockEvents = remember {
                    mutableListOf(
                        Event(
                            id = "test1",
                            title = "Computer Science Workshop",
                            clubId = "Computer Science Society",
                            venue = "F1A01",
                            startTime = System.currentTimeMillis(),
                            endTime = System.currentTimeMillis() + 7200000L,
                            capacity = 50,
                            pointsRequested = 10,
                            description = "A programming workshop for students.",
                            status = EventStatus.PENDING
                        ),
                        Event(
                            id = "test2",
                            title = "Badminton Tournament",
                            clubId = "Badminton Club",
                            venue = "Sports Complex",
                            startTime = System.currentTimeMillis(),
                            endTime = System.currentTimeMillis() + 7200000L,
                            capacity = 30,
                            pointsRequested = 5,
                            description = "Inter-club badminton competition.",
                            status = EventStatus.PENDING
                        )
                    )
                }

                val vm = remember {
                    AdminApprovalViewModel(
                        checkAdminCall = { callback ->
                            callback(true, null)
                        },
                        loadPendingCall = { callback ->
                            callback(mockEvents.toList(), null)
                        },
                        approveCall = { id, callback ->
                            mockEvents.removeAll { it.id == id }
                            callback(true, null)
                        },
                        rejectCall = { id, reason, callback ->
                            mockEvents.removeAll { it.id == id }
                            callback(true, null)
                        }
                    )
                }

                AdminApprovalScreen(vm = vm)
            }
        }
    }
}

