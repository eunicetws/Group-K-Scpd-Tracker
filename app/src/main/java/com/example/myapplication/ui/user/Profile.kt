package com.example.myapplication.ui.user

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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.example.myapplication.login.AuthManager
import com.example.myapplication.ui.components.Header
import androidx.activity.compose.BackHandler
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.events.properties.Participants
import com.example.myapplication.ui.clubs.Club
import com.example.myapplication.ui.events.component.EventRow
import com.example.myapplication.ui.events.component.SeeAllEventsPage
import com.example.myapplication.ui.events.component.SeeAllSection
import com.example.myapplication.memberships.Membership
import com.example.myapplication.events.ParticipationManager
import com.example.myapplication.memberships.MembershipManager
import com.example.myapplication.memberships.MembershipRole
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.components.Dropdown
import com.example.myapplication.ui.components.Loading
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.Pink
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.BodyWhiteStyle
import com.google.firebase.firestore.FirebaseFirestore
import com.example.myapplication.ui.theme.PageTitleStyle
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.White
import com.example.myapplication.ui.theme.Black

data class ProfileInfo(
    val name: String,
    val studentID: String,
    val libraryNumber: String,
    val courseName: String,
    val year: String,
    val scpdPoints: Long,
    val totalEvents: Long
)

//TODO: add event here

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
    var participations by remember { mutableStateOf<List<Participants>>(emptyList()) }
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
            MembershipManager.getCommitteeClubs(user.uid) { clubs, _ ->
                committeeClubs = clubs
                val clubIds = mutableListOf<String>()
                for ((_, clubId1) in clubs) {
                    clubIds.add(clubId1)
                }
                MembershipManager.getClubNames(clubIds) { names -> clubNames = names }
            }

            // Events the user signed up for and attended
            loadProfileEvents(
                scope = this,
                uid = user.uid,
                onLoaded = { loadedParticipations, loadedEvents, loadedClubs ->
                    participations = loadedParticipations
                    events = loadedEvents
                    clubs = loadedClubs
                },
                onPoster = { eventId, poster ->
                    val updated = posters.toMutableMap()
                    updated[eventId] = poster
                    posters = updated
                }
            )

            FirebaseFirestore.getInstance()
                .collection("users")
                .document(user.uid)
                .get()
                .addOnSuccessListener { doc ->
                    var name = doc.getString("name")
                    if (name == null) {
                        name = "-"
                    }
                    var studentID = "-"
                    if (doc.get("student_id") != null) {
                        studentID = doc.get("student_id").toString()
                    }
                    var libraryNumber = "-"
                    if (doc.get("libNum") != null) {
                        libraryNumber = doc.get("libNum").toString()
                    }
                    var year = "-"
                    if (doc.getLong("year") != null) {
                        year = doc.getLong("year").toString()
                    }

                    var scpdPoints: Long = 0
                    val pointsValue = doc.getLong("scpd_points")
                    if (pointsValue != null) {
                        scpdPoints = pointsValue
                    }
                    var totalEvents: Long = 0
                    val eventsValue = doc.getLong("total_events")
                    if (eventsValue != null) {
                        totalEvents = eventsValue
                    }

                    profile = ProfileInfo(
                        name = name,
                        studentID = studentID,
                        libraryNumber = libraryNumber,
                        courseName = "-",
                        year = year,
                        scpdPoints = scpdPoints,
                        totalEvents = totalEvents
                    )

                    val courseID = doc.getString("course")
                    val schoolID = doc.getString("school")
                    if (courseID != null) {
                        launch { // co-routine (lightweight task that pauses while it waits) and lets the UI keep running
                            try {
                                val courses = CourseManager.getCourse(schoolID = schoolID, activeFilter = null)
                                for ((courseID1, courseName) in courses) {
                                    if (courseID1 == courseID) {
                                        val current = profile
                                        if (current != null) {
                                            profile = current.copy(courseName = courseName)
                                        }
                                    }
                                }
                            } catch (e: Exception) {
                                message = "Could not load course: " + e.message
                            }
                        }
                    }
                }
                .addOnFailureListener { e ->
                    message = "Could not load profile: " + e.message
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
            } else if (error != null) {
                message = error
            } else {
                message = "Could not switch role"
            }
        }
    }

    Box(modifier) {
        ProfileContent(
            profile = profile,
            message = message,
            modifier = Modifier.fillMaxSize(),
            role = role,
            clubId = clubId,
            committeeClubs = committeeClubs,
            clubNames = clubNames,
            onRoleChange = { picked ->
                if (picked != role && !switching) {
                    var pickedClubId: String? = null
                    if (picked == Role.COMMITTEE) {
                        pickedClubId = MembershipManager.pickClub(clubId, committeeClubs)
                    }
                    switchTo(picked, pickedClubId)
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
            participations = participations,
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
 * Params: uid, onLoaded (sign-ups, their events, clubs), onPoster (event id, first poster)
 *
 * Loads the user's sign-ups, then their events and every club. Posters arrive afterwards through onPoster.
 */
private fun loadProfileEvents(
    scope: CoroutineScope,
    uid: String,
    onLoaded: (List<Participants>, List<Event>, Map<String, Club>) -> Unit,
    onPoster: (String, PosterUpload) -> Unit
) {
    scope.launch {
        // Look up the user's sign-ups and their events
        var participations = listOf<Participants>()
        var events = listOf<Event>()
        try {
            participations = ParticipationManager.getSignUps(uid)
            val eventIds = mutableListOf<String>()
            for ((_, eventId) in participations) {
                eventIds.add(eventId)
            }
            events = EventManager.getEventsByIds(eventIds)
        } catch (e: Exception) {
            print("Error: $e")
        }

        // Look up the clubs, for logos and names
        FirebaseFirestore.getInstance().collection("clubs").get()
            .addOnSuccessListener { snapshot ->
                val clubs = mutableMapOf<String, Club>()
                for (doc in snapshot.documents) {
                    val club = doc.toObject(Club::class.java)
                    if (club != null) {
                        clubs[doc.id] = club
                    }
                }
                onLoaded(participations, events, clubs)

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
            .addOnFailureListener { e ->
                print("Error: $e")
            }
    }
}

/**
 * Params: participations, event
 *
 * The user's sign-up for this event, or null if they did not sign up.
 */
private fun participationFor(participations: List<Participants>, event: Event): Participants? {
    for (participation in participations) {
        if (participation.eventId == event.id) {
            return participation
        }
    }
    return null
}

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
    participations: List<Participants> = emptyList(),
    clubs: Map<String, Club> = emptyMap(),
    posters: Map<String, PosterUpload> = emptyMap(),
    now: Long = System.currentTimeMillis(),
    onSeeAll: (SeeAllSection) -> Unit = {},
    onEventClick: (Event) -> Unit = {}
) {
    // Event rows, the same as Discover: Registered soonest first, Previously Joined newest first
    val soonestFirst = events.sortedBy { event -> event.startTime }
    val newestFirst = events.sortedByDescending { event -> event.endTime }
    val registered: (Event) -> Boolean = { event ->
        val participation = participationFor(participations, event)
        participation != null && EventRules.isStillRegistered(participation, event, now)
    }
    val previouslyJoined: (Event) -> Boolean = { event ->
        val participation = participationFor(participations, event)
        participation != null && EventRules.isPreviouslyJoined(participation, event, now)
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
                    Text(profile.name, style = PageTitleStyle, color = Black)
                    Spacer(modifier = Modifier.height(8.dp))
                    InfoText("Student ID: " + profile.studentID)
                    InfoText("Library Number: " + profile.libraryNumber)

                    SectionDivider()

                    TitleText("Course and Year:")
                    Spacer(modifier = Modifier.height(4.dp))
                    InfoText(profile.courseName)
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

                        // Pick the club, only when committee of more than one
                        if (role == Role.COMMITTEE && committeeClubs.size > 1) {
                            val names = mutableListOf<String>()
                            var selectedName = ""
                            for ((_, clubId1) in committeeClubs) {
                                var name = clubNames[clubId1]
                                if (name == null) {
                                    name = clubId1
                                }
                                names.add(name)
                                if (clubId1 == clubId) {
                                    selectedName = name
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Dropdown(
                                selected = selectedName,
                                options = names,
                                onSelect = { index -> onClubChange(committeeClubs[index].clubId) },
                                modifier = Modifier.fillMaxWidth(0.85f)
                            )
                        }

                        SectionDivider()
                    }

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

                    if (message.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        InfoText(message, MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun TitleText(text: String) {
    Text(text, style = SectionTitleStyle, color = Black)
}

@Composable
private fun InfoText(text: String, color: Color = Black) {
    Text(text, style = BodyStyle, color = color, textAlign = TextAlign.Center)
}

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

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        modifier = Modifier
            .fillMaxWidth(0.85f)
            .padding(vertical = 16.dp),
        thickness = 3.dp,
        color = LightBlue
    )
}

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
            participations = participations,
            clubs = clubs,
            now = now
        )
    }
}
