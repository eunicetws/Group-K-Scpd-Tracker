package com.example.myapplication.ui.events

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.myapplication.R
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventForm
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.properties.EventSession
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.PosterUpload
import com.example.myapplication.login.AuthManager
import com.example.myapplication.notifications.AppNotificationManager
import com.example.myapplication.notifications.EventReminders
import com.example.myapplication.notifications.PhoneNotifications
import com.example.myapplication.notifications.ReminderRules
import com.example.myapplication.participations.ParticipationManager
import com.example.myapplication.ui.clubs.Club
import com.example.myapplication.ui.clubs.ClubLogo
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.components.HeaderBack
import com.example.myapplication.ui.components.MessagePopup
import com.example.myapplication.ui.events.component.DetailRow
import com.example.myapplication.ui.events.component.PillButton
import com.example.myapplication.ui.events.component.PosterCarousel
import com.example.myapplication.ui.events.component.PosterFullScreen
import com.example.myapplication.ui.events.component.RemoveButton
import com.example.myapplication.ui.events.component.SectionDivider
import com.example.myapplication.ui.events.component.samplePoster
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.PageTitleStyle
import com.example.myapplication.ui.theme.White
import java.util.Locale

/**
 * Params: event, posters, club, isSignedUp, modifier, message (error to show), onBack, onSignUp, onCancel, onClubClick
 *
 * The page students see for one event: posters, details, description, and Sign Up or Cancel.
 */
@Composable
fun EventDetailsPage(
    event: Event,
    posters: List<PosterUpload>,
    club: Club?,
    isSignedUp: Boolean,
    modifier: Modifier = Modifier,
    message: String? = null,
    onBack: () -> Unit = {},
    onSignUp: () -> Unit = {},
    onCancel: () -> Unit = {},
    onClubClick: (Club) -> Unit = {}
) {
    var posterIndex by remember { mutableIntStateOf(0) }
    var showFull by remember { mutableStateOf(false) }

    // Keep the poster number inside the list
    var shownIndex = posterIndex
    if (shownIndex > posters.size - 1) {
        shownIndex = posters.size - 1
    }
    if (shownIndex < 0) {
        shownIndex = 0
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(White)
    ) {
        HeaderBack(onBackClick = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Posters, title and club
            PosterCarousel(
                posters = posters,
                index = shownIndex,
                onIndexChange = { newIndex -> posterIndex = newIndex },
                onPosterClick = { showFull = true }
            )
            Spacer(Modifier.height(20.dp))
            Text(event.title, style = PageTitleStyle, textAlign = TextAlign.Center)
            if (club != null) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.clickable { onClubClick(club) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ClubLogo(club = club, size = 36)
                    Spacer(Modifier.width(10.dp))
                    Text(club.name, style = BodyStyle)
                }
            }

            SectionDivider()

            // Details
            DetailRow("Date, Time", null) {
                Column {
                    for (session in eventSessions(event)) {
                        Text(EventForm.formatSession(session), style = BodyStyle)
                    }
                }
            }
            DetailRow("Venue", null) {
                Text(event.venue, style = BodyStyle)
            }
            DetailRow("Price", null) {
                Column {
                    for (line in priceLines(event)) {
                        Text(line, style = BodyStyle)
                    }
                }
            }
            DetailRow("Scpd", null) {
                Text(event.pointsRequested.toString(), style = BodyStyle)
            }

            SectionDivider()

            // Description
            var description = event.description
            var descriptionStyle = BodyStyle
            if (description.isBlank()) {
                description = "No description"
                descriptionStyle = HintStyle
            }
            Text(description, style = descriptionStyle, modifier = Modifier.fillMaxWidth())

            SectionDivider()

            // Sign Up, Cancel or Full
            if (message != null) {
                Text(message, style = ErrorStyle, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
            }
            val isFull = event.capacity > 0 && event.bookedCount >= event.capacity
            if (isSignedUp) {
                Text("You have signed up for this event", style = BodyStyle, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                RemoveButton(text = "Cancel", onClick = onCancel)
            } else if (isFull) {
                PillButton(text = "Full", onClick = {}, enabled = false)
            } else {
                PillButton(text = "Sign Up", onClick = onSignUp)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showFull && posters.isNotEmpty()) {
        PosterFullScreen(posters[shownIndex], onClose = { showFull = false })
    }
}

/**
 * Params: event
 *
 * The event's dates. Older events have no dates list, so their start and end time are used.
 */
internal fun eventSessions(event: Event): List<EventSession> {
    if (event.sessions.isNotEmpty()) {
        return event.sessions
    }
    return listOf(EventSession(event.startTime, event.endTime))
}

/**
 * Params: price
 *
 * "Free" for 0, otherwise the price in ringgit, e.g. "RM30".
 */
private fun priceText(price: Double): String {
    if (price <= 0.0) {
        return "Free"
    }
    if (price == Math.floor(price)) {
        return "RM" + price.toLong()
    }
    return String.format(Locale.US, "RM%.2f", price)
}

/**
 * Params: event
 *
 * One price line if members and non-members pay the same, otherwise one line each.
 */
internal fun priceLines(event: Event): List<String> {
    if (event.memberPrice == event.nonMemberPrice) {
        if (event.memberPrice <= 0.0) {
            return listOf("Free")
        }
        return listOf(priceText(event.memberPrice) + " per person")
    }
    return listOf(
        "Member: " + priceText(event.memberPrice),
        "Non-member: " + priceText(event.nonMemberPrice)
    )
}

/**
 * Params: event, club, modifier, onBack, onBookedChange (new bookedCount after signing up or cancelling), onClubClick
 *
 * Loads the event's posters and the user's sign-up, and saves Sign Up and Cancel to Firestore.
 */
@Composable
fun EventDetailsPageFirebase(
    event: Event,
    club: Club?,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onBookedChange: (Int) -> Unit = {},
    onClubClick: (Club) -> Unit = {}
) {
    val inPreviewPane = LocalInspectionMode.current
    var posters by remember { mutableStateOf<List<PosterUpload>>(emptyList()) }
    var isSignedUp by remember { mutableStateOf(false) }
    var booked by remember { mutableIntStateOf(event.bookedCount) }
    var popup by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val context = LocalContext.current

    BackHandler { onBack() }

    // Show an error as a pop-up, and save it for the Notification page
    val showError: (String) -> Unit = { text ->
        popup = text
        val user = AuthManager.currentUser
        if (user != null) {
            AppNotificationManager.add(user.uid, ReminderRules.errorMessage(text))
        }
    }

    // Sign up, then set the 30 minutes before and starts now reminders
    val signUp: () -> Unit = {
        val user = AuthManager.currentUser
        if (user == null) {
            popup = "Please log in first"
        } else if (!saving) {
            saving = true
            ParticipationManager.signUp(event.id, user.uid) { success, error ->
                saving = false
                if (success) {
                    isSignedUp = true
                    booked = booked + 1
                    onBookedChange(booked)
                    EventReminders.schedule(context, event)
                } else {
                    var reason = error
                    if (reason == null) {
                        reason = "please try again"
                    }
                    showError("Unable to join " + event.title + ": " + reason)
                }
            }
        }
    }

    // Ask for notifications only here, when the user signs up, then sign up whatever they choose
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        signUp()
    }

    // Load the posters and whether the user signed up
    LaunchedEffect(event.id) {
        if (inPreviewPane) {
            return@LaunchedEffect
        }
        EventManager.getPosters(event.id) { loadedPosters, _ -> posters = loadedPosters }
        // A student opened the event, so it counts as one view on its Event Statistics page
        EventManager.recordView(event.id)
        val user = AuthManager.currentUser
        if (user != null) {
            ParticipationManager.isSignedUp(event.id, user.uid) { signedUp -> isSignedUp = signedUp }
        }
    }

    Box(modifier.fillMaxSize()) {
        EventDetailsPage(
            event = event.copy(bookedCount = booked),
            posters = posters,
            club = club,
            isSignedUp = isSignedUp,
            onBack = onBack,
            onClubClick = onClubClick,
            onSignUp = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && PhoneNotifications.needsPermission(context)) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    signUp()
                }
            },
            onCancel = {
                val user = AuthManager.currentUser
                if (user != null && !saving) {
                    saving = true
                    ParticipationManager.cancel(event.id, user.uid) { success, error ->
                        saving = false
                        if (success) {
                            isSignedUp = false
                            if (booked > 0) {
                                booked = booked - 1
                            }
                            onBookedChange(booked)
                            EventReminders.cancel(context, event.id)
                        } else {
                            var reason = error
                            if (reason == null) {
                                reason = "please try again"
                            }
                            showError("Unable to cancel " + event.title + ": " + reason)
                        }
                    }
                }
            }
        )
        DelayedLoading(isLoading = saving)

        val shownPopup = popup
        if (shownPopup != null) {
            MessagePopup(message = shownPopup, isError = true, onClose = { popup = null })
        }
    }
}

/**
 * Params: none
 *
 * A sample event for the previews.
 */
private fun sampleEvent(): Event {
    val sessions = mutableListOf<EventSession>()
    val firstStart = EventForm.toFormattedDate("2026-10-24 12:00")
    val firstEnd = EventForm.toFormattedDate("2026-10-24 13:00")
    val secondStart = EventForm.toFormattedDate("2026-10-25 21:00")
    val secondEnd = EventForm.toFormattedDate("2026-10-25 23:00")
    if (firstStart != null && firstEnd != null && secondStart != null && secondEnd != null) {
        sessions.add(EventSession(firstStart, firstEnd))
        sessions.add(EventSession(secondStart, secondEnd))
    }
    var startTime = 0L
    var endTime = 0L
    if (sessions.isNotEmpty()) {
        startTime = sessions[0].startTime
        endTime = sessions[sessions.size - 1].endTime
    }
    return Event(
        id = "event1",
        clubId = "music",
        title = "Music Festival",
        startTime = startTime,
        endTime = endTime,
        sessions = sessions,
        venue = "F3C09",
        memberPrice = 30.0,
        nonMemberPrice = 30.0,
        pointsRequested = 2,
        description = "A whole new world is waiting for you. Step into a realm where magic meets melody! We are thrilled to invite you to Music Festival.",
        capacity = 100,
        bookedCount = 42,
        status = EventStatus.APPROVED
    )
}

/**
 * Params: none
 *
 * Sample posters for the previews.
 */
@Composable
private fun samplePosters(): List<PosterUpload> {
    val context = LocalContext.current
    val righteous = ResourcesCompat.getFont(context, R.font.righteous)
    return listOf(
        samplePoster("MUSIC", Navy.toArgb(), LightBlue.toArgb(), righteous),
        samplePoster("FESTIVAL", LightBlue.toArgb(), Navy.toArgb(), righteous)
    )
}

@Preview(name = "Event details", showBackground = true, heightDp = 1500)
@Composable
fun EventDetailsPagePreview() {
    MyApplicationTheme {
        EventDetailsPage(
            event = sampleEvent(),
            posters = samplePosters(),
            club = Club(id = "music", name = "Music Society"),
            isSignedUp = false
        )
    }
}

@Preview(name = "Event details - signed up", showBackground = true, heightDp = 1500)
@Composable
fun EventDetailsPageSignedUpPreview() {
    MyApplicationTheme {
        EventDetailsPage(
            event = sampleEvent(),
            posters = samplePosters(),
            club = Club(id = "music", name = "Music Society"),
            isSignedUp = true
        )
    }
}

@Preview(name = "Event details - full", showBackground = true, heightDp = 1500)
@Composable
fun EventDetailsPageFullPreview() {
    MyApplicationTheme {
        EventDetailsPage(
            event = sampleEvent().copy(bookedCount = 100, memberPrice = 30.0, nonMemberPrice = 35.0),
            posters = samplePosters(),
            club = Club(id = "music", name = "Music Society"),
            isSignedUp = false
        )
    }
}
