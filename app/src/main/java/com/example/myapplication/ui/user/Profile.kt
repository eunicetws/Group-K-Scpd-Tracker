/*
 * The student's Profile page: their details, the View As switch, their events and Sign Out.
 * Used by mainApp.
 */
package com.example.myapplication.ui.user

import com.example.myapplication.ui.components.hiddenWhen
import com.example.myapplication.ui.events.component.SectionDivider
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.Role
import com.example.myapplication.courses.CourseManager
import com.example.myapplication.courses.SchoolManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.example.myapplication.login.authentication.AuthManager
import com.example.myapplication.ui.components.Header
import androidx.activity.compose.BackHandler
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.events.properties.Participants
import com.example.myapplication.clubs.properties.Club
import com.example.myapplication.ui.events.component.EventRow
import com.example.myapplication.ui.events.component.SeeAllEventsPage
import com.example.myapplication.ui.events.component.SeeAllSection
import com.example.myapplication.clubs.Membership
import com.example.myapplication.events.ParticipantsManager
import com.example.myapplication.clubs.MembershipManager
import com.example.myapplication.clubs.MembershipRole
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.components.Dropdown
import com.example.myapplication.ui.components.Loading
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.Pink
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.BodyWhiteStyle
import com.example.myapplication.clubs.ClubManager
import com.example.myapplication.ui.theme.PageTitleStyle
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.White
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.user.ProfileInfo
import com.example.myapplication.user.ProfileRules

/**
 * The Profile page: loads the user's details, committee clubs and events from Firestore and shows them with
 * ProfileContent. Switching role or club asks the server for a new session.
 *
 * @param modifier Layout changes from the caller.
 * @param role The role the user is acting as now.
 * @param clubId The club saved with the session, or null.
 * @param onRoleChange Called with the new role and club, once the server has agreed.
 * @param onSignOut Called after the user signs out.
 * @param onEventClick Called with a tapped event and its club.
 */
@Composable
fun Profile(
    modifier: Modifier = Modifier,
    role: Role = Role.STUDENT,
    clubId: String? = null,
    onRoleChange: (Role, String?) -> Unit = { _, _ -> },
    onSignOut: () -> Unit = {},
    onEventClick: (Event, Club?) -> Unit = { _, _ -> }
) {
    var profile by remember { mutableStateOf<ProfileInfo?>(null) }
    var message by remember { mutableStateOf("") }
    var switching by remember { mutableStateOf(false) }
    var committeeClubs by remember { mutableStateOf<List<Membership>>(emptyList()) }
    var clubNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var participants by remember { mutableStateOf<List<Participants>>(emptyList()) }
    var events by remember { mutableStateOf<List<Event>>(emptyList()) }
    var clubs by remember { mutableStateOf<Map<String, Club>>(emptyMap()) }
    var posters by remember { mutableStateOf<Map<String, PosterUpload>>(emptyMap()) }
    var seeAll by remember { mutableStateOf<SeeAllSection?>(null) }

    LaunchedEffect(Unit) {
        val user = AuthManager.currentUser
        if (user == null) {
            message = "You are not logged in"
        } else {
            // Clubs the user is committee of, for View As
            launch {
                try {
                    val clubs = MembershipManager.getCommitteeClubs(user.uid)
                    committeeClubs = clubs
                    val clubIds = mutableListOf<String>()
                    for ((_, clubId1) in clubs) {
                        clubIds.add(clubId1)
                    }
                    clubNames = MembershipManager.getClubNames(clubIds)
                } catch (e: Exception) {
                    print("Error: $e")
                }
            }

            // Events the user signed up for and attended
            loadProfileEvents(
                scope = this,
                uid = user.uid,
                onLoaded = { loadedParticipants, loadedEvents, loadedClubs ->
                    participants = loadedParticipants
                    events = loadedEvents
                    clubs = loadedClubs
                },
                onPoster = { eventId, poster ->
                    val updated = posters.toMutableMap()
                    updated[eventId] = poster
                    posters = updated
                }
            )

            AuthManager.getUserDetails(user.uid) { details, error ->
                if (details == null) {
                    message = "Could not load profile: $error"
                } else {
                    profile = ProfileRules.profileInfo(details)

                    // The course and school are saved as ids, so look up their full names to show
                    val courseID = details.courseId
                    var schoolID = details.schoolId
                    launch { // co-routine (lightweight task that pauses while it waits) and lets the UI keep running
                        try {
                            if (courseID != null) {
                                val courses = CourseManager.getCourse(schoolID = schoolID, activeFilter = null)
                                for ((courseID1, courseName, schoolID1) in courses) {
                                    if (courseID1 == courseID) {
                                        val current = profile
                                        if (current != null) {
                                            profile = current.copy(courseName = courseName)
                                        }
                                        // A user with no school saved still gets the school of their course
                                        if (schoolID == null) {
                                            schoolID = schoolID1
                                        }
                                    }
                                }
                            }
                            val schoolToFind = schoolID
                            if (schoolToFind != null) {
                                val school = SchoolManager.getSchool(schoolToFind)
                                val current = profile
                                if (school != null && current != null) {
                                    profile = current.copy(schoolName = school.schoolName)
                                }
                            }
                        } catch (e: Exception) {
                            message = "Could not load course: " + e.message
                        }
                    }
                }
            }
        }
    }

    // Ask the server for a new session with the role and club
    val switchTo: (Role, String?) -> Unit = { newRole, newClubId ->
        switching = true
        message = ""
        AuthManager.switchRole(newRole, newClubId) { success, error ->
            switching = false
            if (success) {
                onRoleChange(newRole, AuthManager.currentClubId())
            } else {
                message = ProfileRules.switchMessage(error)
            }
        }
    }

    Box(modifier) {
        ProfileContent(
            profile = profile,
            message = message,
            modifier = Modifier.fillMaxSize().hiddenWhen(seeAll != null),
            role = role,
            clubId = clubId,
            committeeClubs = committeeClubs,
            clubNames = clubNames,
            onRoleChange = { picked ->
                if (picked != role && !switching) {
                    if (ProfileRules.mustPickClub(picked, committeeClubs)) {
                        // More than one club, so the user must say which one from the dropdown
                        message = ProfileRules.PICK_CLUB
                    } else {
                        var pickedClubId: String? = null
                        if (picked == Role.COMMITTEE) {
                            pickedClubId = MembershipManager.pickClub(clubId, committeeClubs)
                        }
                        switchTo(picked, pickedClubId)
                    }
                }
            },
            onClubChange = { pickedClubId ->
                if (pickedClubId != clubId && !switching) {
                    switchTo(Role.COMMITTEE, pickedClubId)
                }
            },
            onSignOut = {
                AuthManager.logOut()
                onSignOut()
            },
            events = events,
            participants = participants,
            clubs = clubs,
            posters = posters,
            onSeeAll = { picked -> seeAll = picked },
            onEventClick = { picked -> onEventClick(picked, clubs[picked.clubId]) }
        )

        // See all for Registered or Previously Joined
        val section = seeAll
        if (section != null) {
            BackHandler { seeAll = null }
            SeeAllEventsPage(
                title = section.title,
                onBack = { seeAll = null },
                events = section.events,
                filter = section.filter,
                clubs = clubs,
                posters = posters,
                joinedClubIds = emptySet(),
                onEventClick = { picked -> onEventClick(picked, clubs[picked.clubId]) }
            )
        }
        DelayedLoading(isLoading = switching)
    }
}


/**
 * Loads the user's sign-ups, then their events and every club. Posters arrive afterwards through onPoster.
 *
 * @param scope Where the loading runs, the profile page's.
 * @param uid id of the user.
 * @param onLoaded Called with the sign-ups, their events and every club by its id.
 * @param onPoster Called with an event id and its first poster, once for each event that has one.
 */
private fun loadProfileEvents(
    scope: CoroutineScope,
    uid: String,
    onLoaded: (List<Participants>, List<Event>, Map<String, Club>) -> Unit,
    onPoster: (String, PosterUpload) -> Unit
) {
    scope.launch {
        // Look up the user's sign-ups and their events
        var participants = listOf<Participants>()
        var events = listOf<Event>()
        try {
            participants = ParticipantsManager.getSignUps(uid)
            val eventIds = mutableListOf<String>()
            for ((_, eventId) in participants) {
                eventIds.add(eventId)
            }
            events = EventManager.getEventsByIds(eventIds)
        } catch (e: Exception) {
            print("Error: $e")
        }

        // Look up the clubs, for logos and names. Without them the events still show, without club logos
        var clubs = emptyMap<String, Club>()
        try {
            clubs = ClubManager.getAllClubs()
        } catch (e: Exception) {
            print("Error: $e")
        }
        onLoaded(participants, events, clubs)

        // First posters, the same as Discover
        scope.launch {
            for ((id) in events) {
                try {
                    val poster = EventManager.getFirstPoster(id)
                    if (poster != null) {
                        onPoster(id, poster)
                    }
                } catch (e: Exception) {
                    print("Error: $e")
                }
            }
        }
    }
}

/**
 * The Profile page as it looks, with no Firebase: the loading screen, an error, or the user's details, View As,
 * their registered and previously joined events and Sign Out.
 *
 * @param profile The details to show, or null while loading or if they could not be loaded.
 * @param message An error or hint to show, or an empty text for none.
 * @param modifier Layout changes from the caller.
 * @param role The role the user is acting as.
 * @param clubId The club the user is acting for, or null.
 * @param committeeClubs The clubs the user is committee of. View As is hidden when there are none.
 * @param clubNames Each club's name by its id, for the dropdown.
 * @param onRoleChange Called with the role that was pressed.
 * @param onClubChange Called with the id of the club picked in the dropdown.
 * @param onSignOut Called when Sign Out is tapped.
 * @param events The events the user signed up for.
 * @param participants The user's sign-ups for those events.
 * @param clubs Every club by its id, for names and logos.
 * @param posters Each event's first poster by the event id.
 * @param now The time used to decide which events are registered and previously joined, in milliseconds.
 * @param offlineNote Null while online. Without signal, the note to show at the top: the registered and previously
 * joined events and Sign Out are then not shown.
 * @param onSeeAll Called with the row to open in full.
 * @param onEventClick Called with a tapped event.
 */
@Composable
fun ProfileContent(
    profile: ProfileInfo?,
    message: String,
    modifier: Modifier = Modifier,
    role: Role = Role.STUDENT,
    clubId: String? = null,
    committeeClubs: List<Membership> = emptyList(),
    clubNames: Map<String, String> = emptyMap(),
    onRoleChange: (Role) -> Unit = {},
    onClubChange: (String) -> Unit = {},
    onSignOut: () -> Unit = {},
    events: List<Event> = emptyList(),
    participants: List<Participants> = emptyList(),
    clubs: Map<String, Club> = emptyMap(),
    posters: Map<String, PosterUpload> = emptyMap(),
    now: Long = System.currentTimeMillis(),
    // Set without signal: shown at the top, and the parts that need signal are replaced or hidden
    offlineNote: String? = null,
    onSeeAll: (SeeAllSection) -> Unit = {},
    onEventClick: (Event) -> Unit = {}
) {
    // Event rows, the same as Discover: Registered soonest first, Previously Joined newest first
    val soonestFirst = events.sortedBy { event -> event.startTime }
    val newestFirst = events.sortedByDescending { event -> event.endTime }
    val registered: (Event) -> Boolean = { event -> ProfileRules.isRegistered(participants, event, now) }
    val previouslyJoined: (Event) -> Boolean = { event ->
        ProfileRules.isPreviouslyJoined(participants, event, now)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(White)
    ) {
        Header()

        if (profile == null && message.isEmpty()) {
            // still loading
            Loading(modifier = Modifier.weight(1f))
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (profile == null) {
                    InfoText(message, MaterialTheme.colorScheme.error)
                } else {
                    if (offlineNote != null) {
                        InfoText(offlineNote, MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(profile.name, style = PageTitleStyle, color = Black)
                    Spacer(modifier = Modifier.height(8.dp))
                    InfoText("Student ID: " + profile.studentID)
                    InfoText("Library Number: " + profile.libraryNumber)

                    SectionDivider()

                    TitleText("School, Course and Year:")
                    Spacer(modifier = Modifier.height(12.dp))
                    InfoText(profile.schoolName)
                    Spacer(modifier = Modifier.height(10.dp))
                    InfoText(profile.courseName)
                    Spacer(modifier = Modifier.height(10.dp))
                    InfoText("Year " + profile.year)

                    SectionDivider()

                    TitleText("Total Scpd Points: ${profile.scpdPoints}")
                    Spacer(modifier = Modifier.height(4.dp))
                    InfoText("Total Events Joined: ${profile.totalEvents}")

                    SectionDivider()

                    // View As, only for committee members
                    if (committeeClubs.isNotEmpty()) {
                        TitleText("View As")
                        Spacer(modifier = Modifier.height(10.dp))
                        RoleSwitch(role = role, onRoleChange = onRoleChange)

                        // Pick the club, only when committee of more than one. It shows as a student too, so the
                        // club is chosen before switching to Committee, picking one switches to it
                        if (committeeClubs.size > 1) {
                            var selectedName = ProfileRules.CHOOSE_CLUB
                            if (role == Role.COMMITTEE) {
                                selectedName = ProfileRules.selectedClubName(committeeClubs, clubNames, clubId)
                                    ?: ProfileRules.CHOOSE_CLUB
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Dropdown(
                                selected = selectedName,
                                options = ProfileRules.clubOptions(committeeClubs, clubNames),
                                onSelect = { index -> onClubChange(committeeClubs[index].clubId) },
                                modifier = Modifier.fillMaxWidth(0.85f)
                            )
                        }

                        // Shown here, under the dropdown, so a switch error or "Pick a club" is seen straight away
                        if (message.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            InfoText(message, MaterialTheme.colorScheme.error)
                        }

                        SectionDivider()
                    }

                    // The events need signal
                    if (offlineNote == null) {
                        EventRow(
                            title = "Events you have Registered",
                            events = soonestFirst,
                            filter = registered,
                            clubs = clubs,
                            posters = posters,
                            onSeeAll = { onSeeAll(SeeAllSection("Events you have Registered", soonestFirst, registered)) },
                            onEventClick = onEventClick
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        EventRow(
                            title = "Events You Have Previously Joined",
                            events = newestFirst,
                            filter = previouslyJoined,
                            clubs = clubs,
                            posters = posters,
                            onSeeAll = { onSeeAll(SeeAllSection("Events You Have Previously Joined", newestFirst, previouslyJoined)) },
                            onEventClick = onEventClick
                        )

                        SectionDivider()
                    }

                    // Signing out needs the server, without it the user could not get back in
                    if (offlineNote == null) {
                        Button(
                            onClick = onSignOut,
                            modifier = Modifier.size(width = 125.dp, height = 52.dp),
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Pink,
                                contentColor = Black
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                            border = BorderStroke(1.5.dp, Navy)
                        ) {
                            TitleText("Sign Out")
                        }
                    }

                    // Without View As the message has no dropdown to sit under, so it is at the bottom
                    if (message.isNotEmpty() && committeeClubs.isEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        InfoText(message, MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

/**
 * A section's title.
 *
 * @param text The title.
 */
@Composable
private fun TitleText(text: String) {
    Text(text, style = SectionTitleStyle, color = Black)
}

/**
 * A centred line of text.
 *
 * @param text The line.
 * @param color Its colour.
 */
@Composable
private fun InfoText(text: String, color: Color = Black) {
    Text(text, style = BodyStyle, color = color, textAlign = TextAlign.Center)
}

/**
 * The pill shaped switch between Student and Committee, also used by View As.
 *
 * @param role The role that is selected.
 * @param onRoleChange Called with the role that was pressed.
 */
@Composable
internal fun RoleSwitch(role: Role, onRoleChange: (Role) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth(0.85f)
            .height(52.dp)
            .clip(RoundedCornerShape(50))
            .background(Navy)
            .border(1.5.dp, Navy, RoundedCornerShape(50))
    ) {
        for (option in Role.entries) {
            RoleOption(
                role = option,
                isSelected = option == role,
                onClick = { onRoleChange(option) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * One side of the switch.
 *
 * @param role The role this side stands for.
 * @param isSelected True to draw it raised and light blue.
 * @param onClick Called when it is pressed.
 * @param modifier Layout changes from the caller.
 */
@Composable
private fun RoleOption(role: Role, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    var background = Navy
    var textStyle = BodyWhiteStyle
    var elevation = 0.dp
    if (isSelected) {
        background = LightBlue
        textStyle = BodyStyle
        elevation = 4.dp
    }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .shadow(elevation, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(role.label, style = textStyle)
    }
}

/** The Profile page of a committee member with sample events, in the preview pane. */
@Preview(showSystemUi = true)
@Composable
fun ProfilePreview() {
    val now = System.currentTimeMillis()
    val hour = 60 * 60 * 1000L
    val events = listOf(
        Event(id = "1", clubId = "conspiracy", title = "Career Conspiracies Forum", startTime = now + 24 * hour, endTime = now + 26 * hour, status = EventStatus.APPROVED),
        Event(id = "2", clubId = "students", title = "Pick & Pray", startTime = now + 48 * hour, endTime = now + 50 * hour, status = EventStatus.APPROVED),
        Event(id = "3", clubId = "youth", title = "A Future with EY", startTime = now - 72 * hour, endTime = now - 70 * hour, status = EventStatus.APPROVED),
        Event(id = "4", clubId = "music", title = "Saranam", startTime = now - 48 * hour, endTime = now - 45 * hour, status = EventStatus.APPROVED)
    )
    val participations = listOf(
        Participants(uid = "user1", eventId = "1"),
        Participants(uid = "user1", eventId = "2"),
        Participants(uid = "user1", eventId = "3", attended = true),
        Participants(uid = "user1", eventId = "4", attended = true)
    )
    val clubs = mapOf(
        "conspiracy" to Club(id = "conspiracy", name = "Conspiracy Society"),
        "students" to Club(id = "students", name = "Student Association"),
        "youth" to Club(id = "youth", name = "Youth Entrepreneur Society"),
        "music" to Club(id = "music", name = "Music Society")
    )

    MyApplicationTheme {
        ProfileContent(
            profile = ProfileInfo(
                name = "John Doe",
                studentID = "20853217",
                libraryNumber = "116372189",
                courseName = "Computer Science",
                schoolName = "School of Computer Science",
                year = "3",
                scpdPoints = 20,
                totalEvents = 10
            ),
            message = "",
            role = Role.COMMITTEE,
            clubId = "cs",
            committeeClubs = listOf(
                Membership(uid = "user1", clubId = "cs", role = MembershipRole.COMMITTEE),
                Membership(uid = "user1", clubId = "music", role = MembershipRole.COMMITTEE)
            ),
            clubNames = mapOf("cs" to "Computer Science Society", "music" to "Music Society"),
            events = events,
            participants = participations,
            clubs = clubs,
            now = now
        )
    }
}
