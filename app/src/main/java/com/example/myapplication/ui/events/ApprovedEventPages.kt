package com.example.myapplication.ui.events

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
 * Params: event (an approved event), clubId, modifier, onBack, onCancelled
 *
 * An approved event with its own footer: its details, attendance, sign-ups and participants, and statistics.
 * While it is open the committee footer is hidden, because this footer takes its place.
 */
@Composable
fun ApprovedEventPages(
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
            if (tab == EventTab.Details) {
                ClubEventReadOnlyPageFirebase(
                    event = event,
                    clubId = clubId,
                    modifier = Modifier,
                    onBack = onBack,
                    onEdit = {},
                    onResubmitted = {},
                    onCancelled = onCancelled
                )
            } else if (tab == EventTab.Attendance) {
                //The rotating QR code and check in code need a server to check them, so this page is not built yet
                ComingSoon("Attendance")
            } else if (tab == EventTab.People) {
                EventPeoplePageFirebase(event = event, clubId = clubId, onBack = onBack)
            } else if (tab == EventTab.Statistics) {
                EventStatisticsPageFirebase(event = event, onBack = onBack)
            }
        }

        EventNavigationBar(selected = tab, onSelect = { picked -> tab = picked })
    }
}
