package com.example.myapplication.ui.user

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.myapplication.R
import com.example.myapplication.Role
import com.example.myapplication.courses.CourseManager
import com.example.myapplication.login.AuthManager
import com.example.myapplication.ui.components.Header
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.EventMedia
import com.example.myapplication.events.EventRules
import com.example.myapplication.memberships.Membership
import com.example.myapplication.participations.ParticipationManager
import com.example.myapplication.memberships.MembershipManager
import com.example.myapplication.memberships.MembershipRole
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.components.Dropdown
import com.example.myapplication.ui.components.Loading
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.Pink80
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.BodyWhiteStyle
import com.google.firebase.firestore.FirebaseFirestore
import com.example.myapplication.ui.theme.PageTitleStyle
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.TagStyle

data class ProfileEvent(
    val eventName: String,
    val clubName: String,
    val posterUrl: String = "",
    val eventId: String = ""
)

data class ProfileInfo(
    val name: String,
    val studentID: String,
    val libraryNumber: String,
    val courseName: String,
    val year: String,
    val scpdPoints: Long,
    val totalEvents: Long,
    val eventsRegistered: List<ProfileEvent>,
    val eventsJoined: List<ProfileEvent>
)

//TODO: add event here

@Composable
fun Profile(
    modifier: Modifier = Modifier,
    role: Role = Role.STUDENT,
    clubId: String? = null,
    onRoleChange: (Role, String?) -> Unit = { _, _ -> },
    onSignOut: () -> Unit = {}
) {
    var profile by remember { mutableStateOf<ProfileInfo?>(null) }
    var message by remember { mutableStateOf("") }
    var switching by remember { mutableStateOf(false) }
    var committeeClubs by remember { mutableStateOf<List<Membership>>(emptyList()) }
    var clubNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var registeredEvents by remember { mutableStateOf<List<ProfileEvent>>(emptyList()) }
    var joinedEvents by remember { mutableStateOf<List<ProfileEvent>>(emptyList()) }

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
                uid = user.uid,
                now = System.currentTimeMillis(),
                onLoaded = { registered, joined ->
                    registeredEvents = registered
                    joinedEvents = joined
                },
                onPoster = { eventId, link ->
                    registeredEvents = withPoster(registeredEvents, eventId, link)
                    joinedEvents = withPoster(joinedEvents, eventId, link)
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
                        totalEvents = totalEvents,
                        eventsRegistered = emptyList(),
                        eventsJoined = emptyList()
                    )

                    val courseID = doc.getString("course")
                    val schoolID = doc.getString("school")
                    if (courseID != null) {
                        CourseManager.getCourse(schoolID = schoolID, activeFilter = null) { courses, error ->
                            if (error != null) {
                                message = "Could not load course: $error"
                            }
                            for ((courseID1, courseName) in courses) {
                                if (courseID1 == courseID) {
                                    val current = profile
                                    if (current != null) {
                                        profile = current.copy(courseName = courseName)
                                    }
                                }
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

    // Put the loaded events into the profile
    var shownProfile: ProfileInfo? = null
    val loadedProfile = profile
    if (loadedProfile != null) {
        shownProfile = loadedProfile.copy(eventsRegistered = registeredEvents, eventsJoined = joinedEvents)
    }

    Box(modifier) {
        ProfileContent(
            profile = shownProfile,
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
            }
        )
        DelayedLoading(isLoading = switching)
    }
}


/**
 * Params: uid, now, onLoaded (registered events, previously joined events), onPoster (event id, poster link)
 *
 * Loads the user's sign-ups, then their events and clubs, and splits them into Registered and Previously Joined.
 * Registered only has events that have not ended. Posters arrive afterwards through onPoster.
 */
private fun loadProfileEvents(
    uid: String,
    now: Long,
    onLoaded: (List<ProfileEvent>, List<ProfileEvent>) -> Unit,
    onPoster: (String, String) -> Unit
) {
    ParticipationManager.getParticipations(uid) { participations, _ ->
        // Look up the events
        val eventIds = mutableListOf<String>()
        for (participation in participations) {
            eventIds.add(participation.eventId)
        }
        EventManager.getEventsByIds(eventIds) { events, _ ->
            // Look up the club names
            FirebaseFirestore.getInstance().collection("clubs").get()
                .addOnSuccessListener { snapshot ->
                    val clubNames = mutableMapOf<String, String>()
                    for (doc in snapshot.documents) {
                        val name = doc.getString("name")
                        if (name != null) {
                            clubNames[doc.id] = name
                        }
                    }

                    // Split into Registered and Previously Joined
                    val registered = mutableListOf<ProfileEvent>()
                    val joined = mutableListOf<ProfileEvent>()
                    for (event in events.sortedBy { event -> event.startTime }) {
                        var clubName = clubNames[event.clubId]
                        if (clubName == null) {
                            clubName = ""
                        }
                        val card = ProfileEvent(eventName = event.title, clubName = clubName, eventId = event.id)
                        for (participation in participations) {
                            if (EventRules.isStillRegistered(participation, event, now)) {
                                registered.add(card)
                            } else if (EventRules.isPreviouslyJoined(participation, event, now)) {
                                joined.add(0, card)
                            }
                        }
                    }
                    onLoaded(registered, joined)

                    // Posters saved as Storage links
                    for (event in events) {
                        EventManager.getFirstPoster(event.id) { poster ->
                            if (poster != null && EventMedia.isLink(poster.image)) {
                                onPoster(event.id, poster.image)
                            }
                        }
                    }
                }
                .addOnFailureListener { e ->
                    print("Error: $e")
                }
        }
    }
}

/**
 * Params: events, eventId, link
 *
 * Returns the list with the poster link set on the matching event.
 */
private fun withPoster(events: List<ProfileEvent>, eventId: String, link: String): List<ProfileEvent> {
    val updated = mutableListOf<ProfileEvent>()
    for (event in events) {
        if (event.eventId == eventId) {
            updated.add(event.copy(posterUrl = link))
        } else {
            updated.add(event)
        }
    }
    return updated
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
    onRegisteredClick: () -> Unit = {},
    onJoinedClick: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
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
                    Text(profile.name, style = PageTitleStyle, color = Color.Black)
                    Spacer(modifier = Modifier.height(8.dp))
                    InfoText("Student ID: " + profile.studentID)
                    InfoText("Library Number: " + profile.libraryNumber)

                    SectionDivider()

                    TitleText("Course and Year:")
                    Spacer(modifier = Modifier.height(4.dp))
                    InfoText(profile.courseName)
                    InfoText("Year " + profile.year)

                    SectionDivider()

                    TitleText("Total Scpd Points: " + profile.scpdPoints)
                    Spacer(modifier = Modifier.height(4.dp))
                    InfoText("Total Events Joined: " + profile.totalEvents)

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
                            for (membership in committeeClubs) {
                                var name = clubNames[membership.clubId]
                                if (name == null) {
                                    name = membership.clubId
                                }
                                names.add(name)
                                if (membership.clubId == clubId) {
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

                    EventSection(
                        title = "Events you have Registered",
                        events = profile.eventsRegistered,
                        onArrowClick = onRegisteredClick
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    EventSection(
                        title = "Events You Have Previously Joined",
                        events = profile.eventsJoined,
                        onArrowClick = onJoinedClick
                    )

                    SectionDivider()

                    Button(
                        onClick = onSignOut,
                        modifier = Modifier.size(width = 125.dp, height = 52.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Pink80,
                            contentColor = Color.Black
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
    Text(text, style = SectionTitleStyle, color = Color.Black)
}

@Composable
private fun InfoText(text: String, color: Color = Color.Black) {
    Text(text, style = BodyStyle, color = color, textAlign = TextAlign.Center)
}

@Composable
private fun RoleSwitch(role: Role, onRoleChange: (Role) -> Unit) {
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

@Composable
private fun EventSection(
    title: String,
    events: List<ProfileEvent>,
    onArrowClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    onArrowClick()
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = SectionTitleStyle,
                color = Color.Black
            )
            Icon(
                painter = painterResource(R.drawable.icon_arrowdown),
                contentDescription = "See all",
                modifier = Modifier
                    .size(16.dp)
                    .rotate(-90f),
                tint = Color.Black
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (events.isEmpty()) {
            InfoText("No events yet", Color.Gray)
        } else {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (event in events) {
                    EventCard(event)
                }
            }
        }
    }
}

@Composable
private fun EventCard(event: ProfileEvent) {
    Column(modifier = Modifier.width(130.dp)) {
        Box(
            modifier = Modifier
                .size(width = 130.dp, height = 170.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(LightBlue),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = event.eventName,
                modifier = Modifier.padding(8.dp),
                style = SmallTitleStyle,
                color = Color.Black,
                textAlign = TextAlign.Center
            )
            if (event.posterUrl.isNotEmpty()) {
                AsyncImage(
                    model = event.posterUrl,
                    contentDescription = event.eventName + " poster",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (event.clubName.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(LightBlue)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(event.clubName, style = TagStyle, color = Color.Black, maxLines = 2)
            }
        }
    }
}


@Preview(showSystemUi = true)
@Composable
fun ProfilePreview() {
    val registered = mutableListOf<ProfileEvent>()
    registered.add(ProfileEvent("Career Conspiracies Forum", "Conspiracy Society"))
    registered.add(ProfileEvent("Pick & Pray", "Student Association"))

    val joined = mutableListOf<ProfileEvent>()
    joined.add(ProfileEvent("A Future with EY", "Youth Entrepreneur Society"))
    joined.add(ProfileEvent("Saranam", "Music Society"))

    MyApplicationTheme {
        ProfileContent(
            profile = ProfileInfo(
                name = "John Doe",
                studentID = "20853217",
                libraryNumber = "116372189",
                courseName = "Computer Science",
                year = "3",
                scpdPoints = 20,
                totalEvents = 10,
                eventsRegistered = registered,
                eventsJoined = joined
            ),
            message = "",
            role = Role.COMMITTEE,
            clubId = "cs",
            committeeClubs = listOf(
                Membership(uid = "user1", clubId = "cs", role = MembershipRole.COMMITTEE),
                Membership(uid = "user1", clubId = "music", role = MembershipRole.COMMITTEE)
            ),
            clubNames = mapOf("cs" to "Computer Science Society", "music" to "Music Society")
        )
    }
}
