package com.example.myapplication.ui.events

import kotlinx.coroutines.launch
import com.example.myapplication.Filter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.myapplication.R
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.memberships.MembershipManager
import com.example.myapplication.ui.clubs.Club
import com.example.myapplication.ui.clubs.ClubLogo
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.components.HeaderDiscover
import com.example.myapplication.ui.events.component.PosterImage
import com.example.myapplication.ui.events.component.samplePoster
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.TagStyle
import com.example.myapplication.ui.theme.White
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun DiscoverPage(
    events: List<Event>,
    clubs: Map<String, Club>,
    posters: Map<String, PosterUpload>,
    modifier: Modifier = Modifier,
    joinedClubIds: Set<String> = emptySet(),
    now: Long = System.currentTimeMillis(),
    message: String? = null,
    onBellClick: () -> Unit = {},
    onSeeAll: (SeeAllSection) -> Unit = {},
    onEventClick: (Event) -> Unit = {}
) {
    // Each row's order
    val soonestFirst = events.sortedBy { event -> event.startTime }
    val mostPopular = Filter.sortByNumber(soonestFirst, true) { event -> event.bookedCount }
    val newestPosted = EventRules.sortByRecent(soonestFirst, true)

    // Each row's filter, shared with its See all page
    val ongoing: (Event) -> Boolean = { event -> EventRules.isOngoing(event, now) }
    val notEnded: (Event) -> Boolean = { event -> EventRules.isNotEnded(event, now) }
    val yourClubs: (Event) -> Boolean = { event -> EventRules.isNotEnded(event, now) && EventRules.isFromJoinedClubs(event, joinedClubIds) }

    var yourClubsEmptyText = "No events yet"
    if (joinedClubIds.isEmpty()) {
        yourClubsEmptyText = "Join a club to see its events here"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(White)
    ) {
        HeaderDiscover(onBellClick = onBellClick)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, top = 20.dp, bottom = 20.dp)
        ) {
            if (message != null) {
                Text(message, style = ErrorStyle, modifier = Modifier.padding(end = 20.dp, bottom = 12.dp))
            }

            EventRow(
                title = "Ongoing Events",
                events = soonestFirst,
                filter = ongoing,
                clubs = clubs,
                posters = posters,
                onSeeAll = { onSeeAll(SeeAllSection("Ongoing Events", soonestFirst, ongoing)) },
                onEventClick = onEventClick
            )
            Spacer(Modifier.height(28.dp))
            EventRow(
                title = "Popular Events",
                events = mostPopular,
                filter = notEnded,
                clubs = clubs,
                posters = posters,
                onSeeAll = { onSeeAll(SeeAllSection("Popular Events", mostPopular, notEnded, startSort = EventSort.POPULARITY)) },
                onEventClick = onEventClick
            )
            Spacer(Modifier.height(28.dp))
            EventRow(
                title = "Your Club's Events",
                events = soonestFirst,
                filter = yourClubs,
                clubs = clubs,
                posters = posters,
                emptyText = yourClubsEmptyText,
                onSeeAll = { onSeeAll(SeeAllSection("Your Club's Events", soonestFirst, notEnded, startJoinedOnly = true)) },
                onEventClick = onEventClick
            )
            Spacer(Modifier.height(28.dp))
            EventRow(
                title = "New Events",
                events = newestPosted,
                filter = notEnded,
                clubs = clubs,
                posters = posters,
                onSeeAll = { onSeeAll(SeeAllSection("New Events", newestPosted, notEnded, startSort = EventSort.RECENT)) },
                onEventClick = onEventClick
            )
        }
    }
}

@Composable
fun EventRow(
    title: String,
    events: List<Event>,
    filter: (Event) -> Boolean,
    clubs: Map<String, Club>,
    posters: Map<String, PosterUpload>,
    modifier: Modifier = Modifier,
    emptyText: String = "No events yet",
    onSeeAll: () -> Unit = {},
    onEventClick: (Event) -> Unit = {}
) {
    val shown = mutableListOf<Event>()
    for (event in events) {
        if (filter(event)) {
            shown.add(event)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 20.dp)
                .clickable { onSeeAll() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = SectionTitleStyle, modifier = Modifier.weight(1f))
            Icon(
                painter = painterResource(R.drawable.icon_arrowdown),
                contentDescription = "See all " + title,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(-90f),
                tint = Black
            )
        }

        Spacer(Modifier.height(12.dp))

        if (shown.isEmpty()) {
            Text(emptyText, style = HintStyle)
        } else {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                for (event in shown) {
                    EventPosterCard(
                        event = event,
                        club = clubs[event.clubId],
                        poster = posters[event.id],
                        onClick = { onEventClick(event) }
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
        }
    }
}

@Composable
private fun EventPosterCard(event: Event, club: Club?, poster: PosterUpload?, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(130.dp)
            .clickable { onClick() }
    ) {
        val posterShape = Modifier
            .size(width = 130.dp, height = 180.dp)
            .clip(RoundedCornerShape(4.dp))
        if (poster == null) {
            Box(
                modifier = posterShape.background(LightBlue),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    event.title,
                    style = SmallTitleStyle,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(8.dp)
                )
            }
        } else {
            PosterImage(poster = poster, modifier = posterShape)
        }

        Spacer(Modifier.height(8.dp))

        if (club != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClubLogo(club = club, size = 24)
                Spacer(Modifier.width(6.dp))
                Text(club.name, style = TagStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun DiscoverPageFirebase(
    modifier: Modifier = Modifier,
    onEventClick: (Event, Club?) -> Unit = { _, _ -> },
    onBellClick: () -> Unit = {}
) {
    val inPreviewPane = LocalInspectionMode.current
    var events by remember { mutableStateOf<List<Event>>(emptyList()) }
    var clubs by remember { mutableStateOf<Map<String, Club>>(emptyMap()) }
    var posters by remember { mutableStateOf<Map<String, PosterUpload>>(emptyMap()) }
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var joinedClubIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var seeAll by remember { mutableStateOf<SeeAllSection?>(null) }

    LaunchedEffect(Unit) {
        if (inPreviewPane) {
            loading = false
            return@LaunchedEffect
        }

        // Clubs the user has joined, for Joined Clubs only
        val user = FirebaseAuth.getInstance().currentUser
        if (user != null) {
            MembershipManager.getJoinedClubIds(user.uid) { joined ->
                joinedClubIds = joined
            }
        }

        FirebaseFirestore.getInstance().collection("clubs").get()
            .addOnSuccessListener { snapshot ->
                val loadedClubs = mutableMapOf<String, Club>()
                for (doc in snapshot.documents) {
                    val club = doc.toObject(Club::class.java)
                    if (club != null) {
                        loadedClubs[doc.id] = club
                    }
                }
                clubs = loadedClubs
            }
            .addOnFailureListener { e ->
                print("Error: $e")
            }

        // Load the approved events
        var loadedEvents = listOf<Event>()
        var error: String? = null
        try {
            loadedEvents = EventManager.getApprovedEvents()
        } catch (e: Exception) {
            print("Error: $e")
            error = e.message
        }
        events = loadedEvents
        message = error
        loading = false

        // Then each event's first poster
        for (event in loadedEvents) {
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

    // Show a section's See all page, or Discover
    val section = seeAll
    Box(modifier.fillMaxSize()) {
        if (section != null) {
            BackHandler { seeAll = null }
            SeeAllEventsPage(
                title = section.title,
                onBack = { seeAll = null },
                events = section.events,
                filter = section.filter,
                startJoinedOnly = section.startJoinedOnly,
                startPickedClubs = section.startPickedClubs,
                startSort = section.startSort,
                clubs = clubs,
                posters = posters,
                joinedClubIds = joinedClubIds,
                onEventClick = { picked -> onEventClick(picked, clubs[picked.clubId]) }
            )
        } else {
            DiscoverPage(
                events = events,
                clubs = clubs,
                posters = posters,
                message = message,
                joinedClubIds = joinedClubIds,
                onBellClick = onBellClick,
                onSeeAll = { picked -> seeAll = picked },
                onEventClick = { picked -> onEventClick(picked, clubs[picked.clubId]) }
            )
        }

        DelayedLoading(isLoading = loading)
    }
}

private const val HOUR = 60 * 60 * 1000L

private fun sampleEvents(now: Long): List<Event> {
    return listOf(
        Event(id = "1", clubId = "conspiracy", title = "Career Conspiracies Forum", startTime = now - HOUR, endTime = now + HOUR, status = EventStatus.APPROVED),
        Event(id = "2", clubId = "students", title = "Pick & Pray", startTime = now + 10 * 60 * 1000L, endTime = now + 3 * HOUR, status = EventStatus.APPROVED),
        Event(id = "3", clubId = "music", title = "Music Festival", startTime = now + 48 * HOUR, endTime = now + 51 * HOUR, status = EventStatus.APPROVED),
        Event(id = "4", clubId = "youth", title = "Youth Entrepreneur Talk", startTime = now + 72 * HOUR, endTime = now + 74 * HOUR, status = EventStatus.APPROVED),
        Event(id = "5", clubId = "youth", title = "A Future with EY", startTime = now - 72 * HOUR, endTime = now - 70 * HOUR, status = EventStatus.APPROVED),
        Event(id = "6", clubId = "music", title = "Saranam", startTime = now - 48 * HOUR, endTime = now - 45 * HOUR, status = EventStatus.APPROVED)
    )
}

private fun sampleClubs(): Map<String, Club> {
    return mapOf(
        "conspiracy" to Club(id = "conspiracy", name = "Conspiracy Society"),
        "students" to Club(id = "students", name = "Student Association"),
        "music" to Club(id = "music", name = "Music Society"),
        "youth" to Club(id = "youth", name = "Youth Entrepreneur Society")
    )
}

@Preview(name = "Discover", showBackground = true, heightDp = 1100)
@Composable
fun DiscoverPagePreview() {
    val context = LocalContext.current
    val righteous = ResourcesCompat.getFont(context, R.font.righteous)
    val now = System.currentTimeMillis()
    val posters = mapOf(
        "1" to samplePoster("CCF", Navy.toArgb(), White.toArgb(), righteous),
        "2" to samplePoster("PICK & PRAY", LightBlue.toArgb(), Navy.toArgb(), righteous),
        "3" to samplePoster("MUSIC", Navy.toArgb(), LightBlue.toArgb(), righteous),
        "5" to samplePoster("EY", LightBlue.toArgb(), Navy.toArgb(), righteous)
    )
    MyApplicationTheme {
        DiscoverPage(events = sampleEvents(now), clubs = sampleClubs(), posters = posters, now = now)
    }
}

@Preview(name = "Discover - empty", showBackground = true, heightDp = 800)
@Composable
fun DiscoverPageEmptyPreview() {
    MyApplicationTheme {
        DiscoverPage(events = emptyList(), clubs = emptyMap(), posters = emptyMap())
    }
}
