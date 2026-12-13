/*
 * Student: one club's page that loads itself, opened from the clubs list or from an event.
 * Used by mainApp. Shows ClubDetailPage with the club's events.
 */
package com.example.myapplication.ui.club.student

import com.example.myapplication.ui.components.hiddenWhen
import androidx.compose.runtime.DisposableEffect
import com.example.myapplication.clubs.ClubManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.clubs.properties.Club
import com.example.myapplication.ui.club.component.ClubDetailPage
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.ui.events.component.SeeAllEventsPage
import com.example.myapplication.ui.events.component.SeeAllSection

/**
 * One club's page that loads itself: the club, its approved events and their posters.
 * Its rows' See all page opens inside it. Can be opened from the clubs list, from an event, or as the
 * committee's Club tab.
 *
 * @param clubId Id of the club.
 * @param modifier Modifier for the page's layout.
 * @param onBack Called when the back arrow is tapped.
 * @param onEventClick Called with the event that was tapped and its club.
 * @param showBack False when the page is a tab and has nowhere to go back to.
 * @param canEdit True for a committee member of this club, which hides Join and Leave.
 * @param showEdit True for the club's president, which shows the Edit button.
 * @param onEdit Called with the club when Edit is tapped.
 * @param footer Shown at the end of the page.
 */
@Composable
fun ClubPageFirebase(
    clubId: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onEventClick: (Event, Club?) -> Unit = { _, _ -> },
    showBack: Boolean = true,
    canEdit: Boolean = false,
    showEdit: Boolean = canEdit,
    onEdit: (Club) -> Unit = {},
    footer: @Composable () -> Unit = {}
) {
    // The preview pane has no Firebase, so it shows the page while the club is loading
    if (LocalInspectionMode.current) {
        ClubDetailPage(
            club = null,
            events = emptyList(),
            onBack = onBack,
            showBack = showBack,
            canEdit = canEdit,
            showEdit = showEdit,
            footer = footer
        )
        return
    }

    var club by remember(clubId) { mutableStateOf<Club?>(null) }
    var events by remember(clubId) { mutableStateOf<List<Event>>(emptyList()) }
    var posters by remember { mutableStateOf<Map<String, PosterUpload>>(emptyMap()) }
    var seeAll by remember { mutableStateOf<SeeAllSection?>(null) }

    // A club page opened from another page goes back. As a tab it has nowhere to go back to.
    if (showBack) {
        BackHandler { onBack() }
    }

    // Listen to the club and its approved events while the page is open, so saved changes show straight away
    DisposableEffect(clubId) {
        val stopClub = ClubManager.listenToClub(clubId) { loadedClub, error ->
            if (error == null) {
                club = loadedClub
            }
        }
        val stopEvents = ClubManager.listenToClubEvents(clubId) { loadedEvents, error ->
            if (error == null) {
                events = loadedEvents
            }
        }
        onDispose {
            stopClub()
            stopEvents()
        }
    }

    // Load each event's first poster, the same as Discover
    LaunchedEffect(events) {
        for ((id) in events) {
            if (!posters.containsKey(id)) {
                try {
                    val poster = EventManager.getFirstPoster(id)
                    if (poster != null) {
                        val updated = posters.toMutableMap()
                        updated[id] = poster
                        posters = updated
                    }
                } catch (e: Exception) {
                    print("Error: $e")
                }
            }
        }
    }

    Box(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().hiddenWhen(seeAll != null)) {
            ClubDetailPage(
                club = club,
                events = events,
                onBack = onBack,
                posters = posters,
                onSeeAll = { picked -> seeAll = picked },
                onEventClick = { picked -> onEventClick(picked, club) },
                showBack = showBack,
                canEdit = canEdit,
                showEdit = showEdit,
                onEdit = {
                    val loadedClub = club
                    if (loadedClub != null) {
                        onEdit(loadedClub)
                    }
                },
                footer = footer
            )
        }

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

@Preview(name = "Loading", showBackground = true, heightDp = 800)
@Composable
fun ClubPagePreview() {
    MyApplicationTheme {
        ClubPageFirebase(clubId = "music")
    }
}
