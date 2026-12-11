package com.example.myapplication.ui.clubs

import com.example.myapplication.ui.events.component.SectionDivider
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.ui.events.component.EventRow
import com.example.myapplication.ui.events.component.SeeAllSection
import com.example.myapplication.ui.AppTab
import com.example.myapplication.ui.NavigationBar
import com.example.myapplication.ui.components.Header
import com.example.myapplication.ui.components.HeaderBack
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.Pink
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.PillButtonStyle
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.White
import com.example.myapplication.login.AuthManager
import com.example.myapplication.memberships.MembershipManager
import com.example.myapplication.memberships.MembershipRole

/**
 * Params: club, events, onBack, posters, onSeeAll, onEventClick, showBack (false when the page is a tab),
 * canEdit (committee of this club: shows Edit instead of Join and Leave), onEdit, footer (shown at the end)
 *
 * Club detail screen shows logo, description, join/leave button, and upcoming/previous events.
 * A committee member of the club sees the same page with Edit, and the View As switch at the end.
 */
@Composable
fun ClubDetailPage(
    club: Club?,
    events: List<Event>,
    onBack: () -> Unit,
    posters: Map<String, PosterUpload> = emptyMap(),
    onSeeAll: (SeeAllSection) -> Unit = {},
    onEventClick: (Event) -> Unit = {},
    showBack: Boolean = true,
    canEdit: Boolean = false,
    onEdit: () -> Unit = {},
    footer: @Composable () -> Unit = {}
) {
    val inPreviewPane = LocalInspectionMode.current
    var roles by remember { mutableStateOf<Set<MembershipRole>>(emptySet()) }

    var clubId: String? = null
    if (club != null) {
        clubId = club.id
    }

    //Load the user's roles in this club from the memberships table
    LaunchedEffect(clubId) {
        roles = emptySet()
        val user = AuthManager.currentUser
        if (!inPreviewPane && clubId != null && user != null) {
            MembershipManager.getRoles(user.uid, clubId) { loadedRoles -> roles = loadedRoles }
        }
    }

    //Join adds the user's MEMBER row
    val onJoin: () -> Unit = {
        val user = AuthManager.currentUser
        if (clubId != null && user != null) {
            MembershipManager.joinClub(user.uid, clubId) { success, _ ->
                if (success) {
                    val updated = roles.toMutableSet()
                    updated.add(MembershipRole.MEMBER)
                    roles = updated
                }
            }
        }
    }

    //Leave deletes the user's MEMBER row
    val onLeave: () -> Unit = {
        val user = AuthManager.currentUser
        if (clubId != null && user != null) {
            MembershipManager.leaveClub(user.uid, clubId) { success, _ ->
                if (success) {
                    val updated = roles.toMutableSet()
                    updated.remove(MembershipRole.MEMBER)
                    roles = updated
                }
            }
        }
    }

    //Joined as a member
    val joined = roles.contains(MembershipRole.MEMBER)

    //Event rows
    val now = remember { System.currentTimeMillis() }
    val soonestFirst = events.sortedBy { event -> event.startTime }
    val newestFirst = events.sortedByDescending { event -> event.endTime }
    val thisClub = mutableSetOf<String>()
    if (clubId != null) {
        thisClub.add(clubId)
    }
    val upcoming: (Event) -> Boolean = { event -> EventRules.isNotEnded(event, now) && EventRules.isFromClubs(event, thisClub) }
    val previous: (Event) -> Boolean = { event -> EventRules.isPrevious(event, now) && EventRules.isFromClubs(event, thisClub) }
    val clubs = mutableMapOf<String, Club>()
    if (club != null) {
        clubs[club.id] = club
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(White)
    ) {
        if (showBack) {
            HeaderBack(onBackClick = onBack)
        } else {
            Header()
        }

        //Show loading spinner if club data hasn't loaded yet
        if (club == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Navy)
            }
            return@Column
        }

        //Main content column for club info
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ClubLogo(club, size = 170)
            Spacer(Modifier.height(12.dp))
            Text(club.name, style = SectionTitleStyle, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))

            //Join button (shown if user hasn't joined yet)
            if (!joined && !canEdit) {
                ClubButton(text = "Join", fillColor = LightBlue, onClick = onJoin)
                Spacer(Modifier.height(12.dp))
            }

            SectionDivider()

            //Club description text
            Text(
                club.description,
                style = BodyStyle,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            )

            //Edit button (shown to the club's committee)
            if (canEdit) {
                ClubButton(text = "Edit", fillColor = LightBlue, onClick = onEdit)
                Spacer(Modifier.height(12.dp))
            }

            SectionDivider()

            //Display event sections if any exist
            Spacer(Modifier.height(16.dp))
            EventRow(
                title = "Upcoming Events",
                events = soonestFirst,
                filter = upcoming,
                clubs = clubs,
                posters = posters,
                onSeeAll = { onSeeAll(SeeAllSection("Upcoming Events", soonestFirst, upcoming, startPickedClubs = thisClub)) },
                onEventClick = onEventClick
            )
            Spacer(Modifier.height(24.dp))
            EventRow(
                title = "Previous Events",
                events = newestFirst,
                filter = previous,
                clubs = clubs,
                posters = posters,
                onSeeAll = { onSeeAll(SeeAllSection("Previous Events", newestFirst, previous, startPickedClubs = thisClub)) },
                onEventClick = onEventClick
            )

            //Leave button (shown to members)
            if (joined && !canEdit) {
                Spacer(Modifier.height(16.dp))
                SectionDivider()
                Spacer(Modifier.height(12.dp))
                ClubButton(text = "Leave", fillColor = Pink, onClick = onLeave)
            }

            //The end of the page, for committee the View As switch with a divider above it
            Spacer(Modifier.height(16.dp))
            if (canEdit) {
                SectionDivider()
                Spacer(Modifier.height(12.dp))
            }
            footer()
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ClubButton(text: String, fillColor: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = fillColor, contentColor = Black),
        border = BorderStroke(1.5.dp, Navy),
        elevation = null,
        modifier = Modifier.width(140.dp)
    ) {
        Text(text, style = PillButtonStyle)
    }
}

//Reusable horizontal divider line
@Composable
private fun SectionDivider() {
    HorizontalDivider(thickness = 2.dp, color = LightBlue)
}

//Section layout containing a title and a horizontal scrolling row of event cards
//Card representing a single event (shows title, date, and venue)
//Preview for testing the detail page UI easily with mock data
@Preview(showBackground = true, heightDp = 800)
@Composable
fun ClubDetailPagePreview() {
    val future = System.currentTimeMillis() + 7 * 24 * 60 * 60 * 1000L
    val past = System.currentTimeMillis() - 7 * 24 * 60 * 60 * 1000L

    MyApplicationTheme {
        Scaffold(
            bottomBar = { NavigationBar(selected = AppTab.Clubs, onSelect = {}) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { padding ->
            Box(Modifier.padding(padding)) {
                ClubDetailPage(
                    club = Club("club1", "Computer Science Society", "We don't code, we build"),
                    events = listOf(
                        Event(
                            id = "1", clubId = "club1", title = "Hackathon", venue = "Lab 3",
                            startTime = future, endTime = future,
                            capacity = 50, bookedCount = 10, pointsRequested = 5, status = EventStatus.APPROVED
                        ),
                        Event(
                            id = "2", clubId = "club1", title = "Chess Night", venue = "Hall A",
                            startTime = past, endTime = past,
                            capacity = 40, bookedCount = 40, pointsRequested = 3, status = EventStatus.APPROVED
                        )
                    ),
                    onBack = {}
                )
            }
        }
    }
}
