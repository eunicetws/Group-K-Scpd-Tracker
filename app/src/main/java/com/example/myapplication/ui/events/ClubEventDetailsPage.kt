package com.example.myapplication.ui.events

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventForm
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.EventRules
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.FileKind
import com.example.myapplication.events.FileUpload
import com.example.myapplication.events.PosterUpload
import com.example.myapplication.participations.ParticipationManager
import com.example.myapplication.ui.clubs.Club
import com.example.myapplication.ui.clubs.ClubLogo
import com.example.myapplication.ui.components.HeaderBack
import com.example.myapplication.ui.events.component.DetailRow
import com.example.myapplication.ui.events.component.PillButton
import com.example.myapplication.ui.events.component.PosterCarousel
import com.example.myapplication.ui.events.component.PosterFullScreen
import com.example.myapplication.ui.events.component.RemoveButton
import com.example.myapplication.ui.events.component.SectionDivider
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.Grey
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.PageTitleStyle
import com.example.myapplication.ui.theme.Red
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.White
import com.google.firebase.firestore.FirebaseFirestore

private val PendingColor = Color(0xFF8A7A00)
private val ApprovedColor = Color(0xFF2E7D32)

/**
 * Params: status
 *
 * The colour of the status title: gold for pending, red for denied, green for approved.
 */
private fun statusColor(status: EventStatus): Color {
    if (status == EventStatus.PENDING) {
        return PendingColor
    }
    if (status == EventStatus.APPROVED) {
        return ApprovedColor
    }
    if (status == EventStatus.REJECTED) {
        return Red
    }
    return Grey
}

/**
 * Params: status
 *
 * The coloured status at the top of a club event page, with a line under it.
 */
@Composable
internal fun StatusTitle(status: EventStatus) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = EventRules.statusLabel(status),
            style = SectionTitleStyle.copy(color = statusColor(status)),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        SectionDivider()
    }
}

/**
 * Params: status, adminComment (the admin's comment, shown if there is one)
 *
 * The status title with the admin's comment under it, for the form of a saved event.
 */
@Composable
internal fun StatusBanner(status: EventStatus, adminComment: String?) {
    Column(modifier = Modifier.fillMaxWidth()) {
        StatusTitle(status)
        if (adminComment != null && adminComment.isNotBlank()) {
            Text("Comment from admin: " + adminComment.trim(), style = BodyStyle)
            Spacer(Modifier.height(8.dp))
        }
    }
}

/**
 * Params: onConfirm, onDismiss
 *
 * Asks before cancelling an event, because it cannot be undone.
 */
@Composable
internal fun CancelEventDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cancel this event?") },
        text = { Text("This cannot be undone.") },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Cancel event") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Keep event") }
        }
    )
}

/**
 * Params: onConfirm, onDismiss
 *
 * Asks before deleting a draft, because it cannot be undone.
 */
@Composable
internal fun DeleteDraftDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete this draft?") },
        text = { Text("The draft, its posters and its files will be deleted. This cannot be undone.") },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Delete draft") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Keep draft") }
        }
    )
}

/**
 * Params: text, dashIfBlank
 *
 * The text to show for something the admin may not have filled in. A dash if it is missing.
 */
private fun textOrDash(text: String?): String {
    if (text == null || text.isBlank()) {
        return "-"
    }
    return text.trim()
}

/**
 * Params: files, kind
 *
 * The names of the files of one kind, for the EPF and Attachments rows.
 */
private fun fileNames(files: List<FileUpload>, kind: FileKind): List<String> {
    val names = mutableListOf<String>()
    for (file in files) {
        if (file.kind == kind) {
            names.add(file.name)
        }
    }
    return names
}

/**
 * Params: event, posters, files, club, actualParticipants (null while loading), modifier,
 * message (error to show), onBack, onEdit, onResubmit, onCancelEvent
 *
 * An event as the club sees it, with the details, the EPF and attachments, and the admin's comment.
 * A pending or denied event has Edit. A denied event can be resubmitted. A pending or approved event
 * can be cancelled. An approved event also shows its sign ups and how many attended.
 */
@Composable
fun ClubEventReadOnlyPage(
    event: Event,
    posters: List<PosterUpload>,
    files: List<FileUpload>,
    club: Club?,
    actualParticipants: Int?,
    modifier: Modifier = Modifier,
    message: String? = null,
    onBack: () -> Unit = {},
    onEdit: () -> Unit = {},
    onResubmit: () -> Unit = {},
    onCancelEvent: () -> Unit = {}
) {
    var posterIndex by remember { mutableIntStateOf(0) }
    var showFull by remember { mutableStateOf(false) }
    var askToCancel by remember { mutableStateOf(false) }

    // Keep the poster number inside the list
    var shownIndex = posterIndex
    if (shownIndex > posters.size - 1) {
        shownIndex = posters.size - 1
    }
    if (shownIndex < 0) {
        shownIndex = 0
    }

    val epfNames = fileNames(files, FileKind.EPF)
    val attachmentNames = fileNames(files, FileKind.ATTACHMENT)
    val decided = event.status == EventStatus.APPROVED || event.status == EventStatus.REJECTED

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
            StatusTitle(event.status)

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
                Row(verticalAlignment = Alignment.CenterVertically) {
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

            // Description, with Edit for an event that can still be changed
            var description = event.description
            var descriptionStyle = BodyStyle
            if (description.isBlank()) {
                description = "No description"
                descriptionStyle = HintStyle
            }
            Text(description, style = descriptionStyle, modifier = Modifier.fillMaxWidth())
            if (EventRules.canEdit(event.status)) {
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    PillButton(text = "Edit", onClick = onEdit)
                }
            }

            SectionDivider()

            // Sign ups
            DetailRow("Target Participants", null) {
                Text(event.targetParticipants.toString(), style = BodyStyle)
            }
            DetailRow("Maximum Sign Up", null) {
                var maximumText = event.capacity.toString()
                if (event.capacity <= 0) {
                    maximumText = "No limit"
                }
                Text(maximumText, style = BodyStyle)
            }
            if (event.status == EventStatus.APPROVED) {
                DetailRow("Actual Sign Ups", null) {
                    Text(event.bookedCount.toString(), style = BodyStyle)
                }
                DetailRow("Actual Participants", null) {
                    var participantsText = "..."
                    if (actualParticipants != null) {
                        participantsText = actualParticipants.toString()
                    }
                    Text(participantsText, style = BodyStyle)
                }
            }

            SectionDivider()

            DetailRow("Category", null) {
                Text(event.category, style = BodyStyle)
            }
            DetailRow("Activity Type", null) {
                Text(event.activityType, style = BodyStyle)
            }

            SectionDivider()

            // Files
            DetailRow("EPF", null) {
                Column {
                    if (epfNames.isEmpty()) {
                        Text("No EPF", style = HintStyle)
                    }
                    for (name in epfNames) {
                        Text(name, style = BodyStyle)
                    }
                }
            }
            DetailRow("Attachments", null) {
                Column {
                    if (attachmentNames.isEmpty()) {
                        Text("None", style = HintStyle)
                    }
                    for (name in attachmentNames) {
                        Text(name, style = BodyStyle)
                    }
                }
            }

            // The admin's decision
            if (decided) {
                SectionDivider()

                DetailRow("Comments", null) {
                    Text(textOrDash(event.rejectionReason), style = BodyStyle)
                }

                SectionDivider()

                var reviewerLabel = "Approved By"
                if (event.status == EventStatus.REJECTED) {
                    reviewerLabel = "Denied By"
                }
                DetailRow(reviewerLabel, null) {
                    Text(textOrDash(event.reviewedByName), style = BodyStyle)
                }
                DetailRow("Email", null) {
                    Text(textOrDash(event.reviewedByEmail), style = BodyStyle)
                }
            }

            SectionDivider()

            if (message != null) {
                Text(message, style = ErrorStyle, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
            }
            if (EventRules.canResubmit(event.status)) {
                PillButton(text = "Resubmit", onClick = onResubmit)
                Spacer(Modifier.height(12.dp))
            }
            // An event that is over can not be cancelled
            if (EventRules.canCancelEvent(event, System.currentTimeMillis())) {
                RemoveButton(text = "Cancel event", onClick = { askToCancel = true })
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showFull && posters.isNotEmpty()) {
        PosterFullScreen(posters[shownIndex], onClose = { showFull = false })
    }
    if (askToCancel) {
        CancelEventDialog(
            onConfirm = {
                askToCancel = false
                onCancelEvent()
            },
            onDismiss = { askToCancel = false }
        )
    }
}

/**
 * Params: event, clubId, modifier, onBack, onResubmitted, onCancelled, onEdit
 *
 * Loads the event's posters, files, club and, once approved, how many attended, and shows them in
 * the read view. Resubmit and Cancel event are saved to Firestore here.
 */
@Composable
internal fun ClubEventReadOnlyPageFirebase(
    event: Event,
    clubId: String?,
    modifier: Modifier,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onResubmitted: () -> Unit,
    onCancelled: () -> Unit
) {
    val inPreviewPane = LocalInspectionMode.current
    var posters by remember { mutableStateOf<List<PosterUpload>>(emptyList()) }
    var files by remember { mutableStateOf<List<FileUpload>>(emptyList()) }
    var club by remember { mutableStateOf<Club?>(null) }
    var actualParticipants by remember { mutableStateOf<Int?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(event.id) {
        if (inPreviewPane) {
            return@LaunchedEffect
        }
        EventManager.getPosters(event.id) { loadedPosters, error ->
            posters = loadedPosters
            if (error != null) {
                message = error
            }
        }
        EventManager.getFiles(event.id) { loadedFiles, error ->
            files = loadedFiles
            if (error != null) {
                message = error
            }
        }
        FirebaseFirestore.getInstance().collection("clubs").document(event.clubId).get()
            .addOnSuccessListener { clubDocument ->
                club = clubDocument.toObject(Club::class.java)
            }
        if (event.status == EventStatus.APPROVED) {
            ParticipationManager.countAttended(event.id) { attended, error ->
                actualParticipants = attended
                if (error != null) {
                    message = error
                }
            }
        }
    }

    ClubEventReadOnlyPage(
        event = event,
        posters = posters,
        files = files,
        club = club,
        actualParticipants = actualParticipants,
        modifier = modifier,
        message = message,
        onBack = onBack,
        onEdit = onEdit,
        onResubmit = {
            if (clubId == null) {
                message = "Only Committee can resubmit"
            } else {
                EventManager.resubmit(event.id, clubId) { success, error ->
                    if (success) {
                        onResubmitted()
                    } else if (error == null) {
                        message = "Could not resubmit the event"
                    } else {
                        message = error
                    }
                }
            }
        },
        onCancelEvent = {
            EventManager.cancelEvent(event.id) { success, error ->
                if (success) {
                    onCancelled()
                } else {
                    message = error
                }
            }
        }
    )
}

/**
 * Params: event, clubId, modifier, onBack, onSubmitted, onDraftSaved, onCancelled, onDeleted, onResubmitted
 *
 * The page a committee member sees for one of the club's events. A draft opens as the form to edit it.
 * Any other event opens as the read view. Edit on a pending or denied event opens the form, and going back
 * from the form returns to the read view. An approved or cancelled event can not be edited.
 */
@Composable
fun ClubEventDetailsPageFirebase(
    event: Event,
    clubId: String?,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onSubmitted: () -> Unit = {},
    onDraftSaved: () -> Unit = {},
    onCancelled: () -> Unit = {},
    onDeleted: () -> Unit = {},
    onResubmitted: () -> Unit = {}
) {
    var editing by remember { mutableStateOf(event.status == EventStatus.DRAFT) }

    if (EventRules.canEdit(event.status) && editing) {
        // A draft was never shown in the read view, so back leaves the page. Others go back to the read view.
        var backFromForm = { editing = false }
        if (event.status == EventStatus.DRAFT) {
            backFromForm = onBack
        }
        BackHandler { backFromForm() }
        CreateEventPageFirebase(
            modifier = modifier,
            clubId = clubId,
            onBack = backFromForm,
            onSubmitted = onSubmitted,
            onDraftSaved = onDraftSaved,
            event = event,
            onCancelled = onCancelled,
            onDeleted = onDeleted
        )
    } else if (event.status == EventStatus.APPROVED) {
        // An approved event has its own footer for its details, attendance, people and statistics
        ApprovedEventPages(
            event = event,
            clubId = clubId,
            modifier = modifier,
            onBack = onBack,
            onCancelled = onCancelled
        )
    } else {
        ClubEventReadOnlyPageFirebase(
            event = event,
            clubId = clubId,
            modifier = modifier,
            onBack = onBack,
            onEdit = { editing = true },
            onResubmitted = onResubmitted,
            onCancelled = onCancelled
        )
    }
}

private fun sampleEvent(status: EventStatus): Event {
    return Event(
        id = "1",
        clubId = "music",
        title = "Music Festival",
        venue = "F3C09",
        startTime = 4_000_000_000_000L,
        endTime = 4_000_003_600_000L,
        pointsRequested = 2,
        targetParticipants = 50,
        capacity = 60,
        bookedCount = 12,
        category = "Music",
        activityType = "Festive",
        description = "A day of music",
        status = status,
        rejectionReason = "The venue is not available on this date",
        reviewedByName = "Admin Name",
        reviewedByEmail = "admin@example.com"
    )
}

private val sampleFiles = listOf(
    FileUpload(FileKind.EPF, "EPF.docx", "application/pdf", ""),
    FileUpload(FileKind.ATTACHMENT, "External Guests.docx", "application/pdf", "")
)

@Preview(name = "Club event - pending", showBackground = true, heightDp = 1400)
@Composable
fun ClubEventPendingPreview() {
    MyApplicationTheme {
        ClubEventReadOnlyPage(
            event = sampleEvent(EventStatus.PENDING),
            posters = emptyList(),
            files = sampleFiles,
            club = Club(id = "music", name = "Music Society"),
            actualParticipants = null
        )
    }
}

@Preview(name = "Club event - denied", showBackground = true, heightDp = 1500)
@Composable
fun ClubEventDeniedPreview() {
    MyApplicationTheme {
        ClubEventReadOnlyPage(
            event = sampleEvent(EventStatus.REJECTED),
            posters = emptyList(),
            files = sampleFiles,
            club = Club(id = "music", name = "Music Society"),
            actualParticipants = null
        )
    }
}

@Preview(name = "Club event - approved", showBackground = true, heightDp = 1600)
@Composable
fun ClubEventApprovedPreview() {
    MyApplicationTheme {
        ClubEventReadOnlyPage(
            event = sampleEvent(EventStatus.APPROVED),
            posters = emptyList(),
            files = sampleFiles,
            club = Club(id = "music", name = "Music Society"),
            actualParticipants = 8
        )
    }
}
