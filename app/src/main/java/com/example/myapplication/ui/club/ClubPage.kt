package com.example.myapplication.ui.clubs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.ui.events.component.SeeAllEventsPage
import com.example.myapplication.ui.events.component.SeeAllSection

/**
 * Params: clubId, modifier, onBack, onEventClick (event and its club)
 *
 * One club's page that loads itself: the club, its approved events and their posters.
 * Its rows' See all page opens inside it. Can be opened from the clubs list or from an event.
 */
@Composable
fun ClubPageFirebase(
    clubId: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onEventClick: (Event, Club?) -> Unit = { _, _ -> },
    showBack: Boolean = true,
    canEdit: Boolean = false,
    onEdit: (Club) -> Unit = {},
    footer: @Composable () -> Unit = {}
) {
    val vm: ClubsViewModel = viewModel(key = "club_" + clubId)
    val club by vm.selectedClub.collectAsState()
    val events by vm.events.collectAsState()
    var posters by remember { mutableStateOf<Map<String, PosterUpload>>(emptyMap()) }
    var seeAll by remember { mutableStateOf<SeeAllSection?>(null) }

    // A club page opened from another page goes back. As a tab it has nowhere to go back to.
    if (showBack) {
        BackHandler { onBack() }
    }

    // Load the club and its events
    LaunchedEffect(clubId) {
        vm.loadClub(clubId)
    }

    // Load each event's first poster, the same as Discover
    LaunchedEffect(events) {
        for (event in events) {
            if (!posters.containsKey(event.id)) {
                try {
                    val poster = EventManager.getFirstPoster(event.id)
                    if (poster != null) {
                        val updated = posters.toMutableMap()
                        updated[event.id] = poster
                        posters = updated
                    }
                } catch (e: Exception) {
                    print("Error: $e")
                }
            }
        }
    }

    Box(modifier.fillMaxSize()) {
        ClubDetailPage(
            club = club,
            events = events,
            onBack = onBack,
            posters = posters,
            onSeeAll = { picked -> seeAll = picked },
            onEventClick = { picked -> onEventClick(picked, club) },
            showBack = showBack,
            canEdit = canEdit,
            onEdit = {
                val loadedClub = club
                if (loadedClub != null) {
                    onEdit(loadedClub)
                }
            },
            footer = footer
        )

        // See all for one of the club's rows
        val section = seeAll
        if (section != null) {
            BackHandler { seeAll = null }
            val clubs = mutableMapOf<String, Club>()
            val loadedClub = club
            if (loadedClub != null) {
                clubs[loadedClub.id] = loadedClub
            }
            SeeAllEventsPage(
                title = section.title,
                onBack = { seeAll = null },
                events = section.events,
                filter = section.filter,
                clubs = clubs,
                posters = posters,
                joinedClubIds = emptySet(),
                startPickedClubs = section.startPickedClubs,
                onEventClick = { picked -> onEventClick(picked, club) }
            )
        }
    }
}
