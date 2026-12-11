/*
 * Committee: an approved event opened from the club's events.
 * Holds the event's own footer (Details, Attendance, Sign-ups and participants, Statistics) and shows the page for the picked tab.
 * Used by ClubEventDetailsPage when the event is approved.
 */
package com.example.myapplication.ui.events.club

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.myapplication.events.properties.Event
import com.example.myapplication.ui.components.ComingSoon
import com.example.myapplication.ui.EventNavigationBar
import com.example.myapplication.ui.EventTab
import com.example.myapplication.ui.LocalHideCommitteeFooter

/**
 * An approved event with its own footer: its details, attendance, sign-ups and participants, and statistics.
 * While it is open the committee footer is hidden
 *
 * @param event An approved event.
 * @param clubId The club the committee member is acting for.
 * @param modifier Layout changes from the caller.
 * @param onBack Called when Back is tapped.
 * @param onCancelled Called after the event is cancelled.
 */
@Composable
fun ApprovedEventFooter(
    event: Event,
    clubId: String?,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onCancelled: () -> Unit = {}
) {
    var tab by remember { mutableStateOf(EventTab.Details) }

    // Hide the committee footer for as long as this event is open
    val hideCommitteeFooter = LocalHideCommitteeFooter.current
    DisposableEffect(Unit) {
        hideCommitteeFooter(true)
        onDispose {
            hideCommitteeFooter(false)
        }
    }

    Column(modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                EventTab.Details -> {
                    ClubEventReadOnlyPageFirebase(
                        event = event,
                        clubId = clubId,
                        modifier = Modifier,
                        onBack = onBack,
                        onEdit = {},
                        onResubmitted = {},
                        onCancelled = onCancelled
                    )
                }
                EventTab.Attendance -> {
                    //The rotating QR code and check in code need a server to check them, so this page is not built yet
                    ComingSoon("Attendance")
                }
                EventTab.People -> {
                    EventPeoplePageFirebase(event = event, clubId = clubId, onBack = onBack)
                }
                EventTab.Statistics -> {
                    EventStatisticsPageFirebase(event = event, onBack = onBack)
                }
            }
        }

        EventNavigationBar(selected = tab, onSelect = { picked -> tab = picked })
    }
}
