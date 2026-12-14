/*
 * Committee: the form for creating an event, or editing a draft, pending or denied event.
 * The top part is CreateEventViewModel, which keeps what is typed, checks the rules and saves the event.
 * The rest is the page that draws the form, plus its popups for dates, posters and files.
 * Used by mainApp (the + button) and ClubEventDetailsPage (Edit, or opening a draft).
 */
package com.example.myapplication.ui.events.club

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.myapplication.Format
import com.example.myapplication.R
import com.example.myapplication.events.properties.EventField
import com.example.myapplication.events.EventForm
import com.example.myapplication.events.properties.EventFormInput
import com.example.myapplication.events.EventMedia
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.properties.EventOptions
import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.events.properties.EventSession
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.FileKind
import com.example.myapplication.events.properties.FileUpload
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.components.HeaderBack
import com.example.myapplication.ui.events.component.SectionDivider
import com.example.myapplication.ui.events.component.ErrorText
import com.example.myapplication.ui.events.component.DetailRow
import com.example.myapplication.ui.events.component.ClubViewRow
import com.example.myapplication.ui.events.component.ClubRow
import com.example.myapplication.ui.events.component.CrossButton
import com.example.myapplication.ui.events.component.RemoveButton
import com.example.myapplication.ui.events.component.AddButton
import com.example.myapplication.ui.events.component.labelText
import com.example.myapplication.ui.events.component.PillButton
import com.example.myapplication.ui.events.component.PosterCarousel
import com.example.myapplication.ui.events.component.PosterFullScreen
import com.example.myapplication.ui.events.component.samplePoster
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.Grey
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.LightGrey
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.Red
import com.example.myapplication.ui.theme.White
import com.example.myapplication.ui.theme.boxColors
import com.example.myapplication.ui.theme.DialogTitleStyle
import com.example.myapplication.ui.theme.DialogDateStyle
import com.example.myapplication.ui.theme.ButtonTextStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.LabelStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.clubs.ClubManager
import com.example.myapplication.clubs.MembershipManager
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.coroutines.CoroutineContext
import com.example.myapplication.events.properties.NewEvent
data class CreateEventUiState(
    val form: EventFormInput = EventFormInput(),
    val errors: Map<EventField, String> = emptyMap(),
    val isSubmitting: Boolean = false,
    val message: String? = null,
    val submitted: Boolean = false,
    val draftSaved: Boolean = false,
    val posters: List<PosterUpload> = emptyList(),
    val epf: FileUpload? = null,
    val attachments: List<FileUpload> = emptyList(),
    // The id of the saved event being edited, null while creating a new one
    val eventId: String? = null
)

// Saves changes to an event and gives back its id, or throws with the message to show
typealias SaveChangesCall = suspend (
    eventId: String,
    clubId: String,
    event: NewEvent,
    posters: List<PosterUpload>,
    files: List<FileUpload>,
    status: EventStatus
) -> String

// Saves a new event and gives back its id, or throws with the message to show
typealias CreateEventCall = suspend (
    clubId: String,
    event: NewEvent,
    posters: List<PosterUpload>,
    files: List<FileUpload>
) -> String

class CreateEventViewModel(
    private val create: CreateEventCall = EventManager::createEvent
) : ViewModel() {

    // Not a constructor parameter, so CreateEventViewModel { ... } still means the create call. Tests replace it.
    var saveDraftCall: CreateEventCall = EventManager::saveDraft

    // Used instead of create and saveDraftCall when a saved event is being edited
    var saveChangesCall: SaveChangesCall = EventManager::saveChanges

    // Where saving runs. The app uses the main thread. Tests use Dispatchers.Unconfined, which runs it straight away
    var dispatcher: CoroutineContext = Dispatchers.Main.immediate

    /**
     * Fills the form with a saved event so it can be edited. The EPF is the file of kind EPF, the rest are attachments.
     *
     * @param event The saved event.
     * @param posters The event's posters.
     * @param files The event's EPF and attachments.
     */
    fun loadEvent(event: Event, posters: List<PosterUpload>, files: List<FileUpload>) {
        var epf: FileUpload? = null
        val attachments = mutableListOf<FileUpload>()
        for (file in files) {
            if (file.kind == FileKind.EPF && epf == null) {
                epf = file
            } else {
                attachments.add(file)
            }
        }
        ui = CreateEventUiState(
            form = EventForm.fromEvent(event),
            posters = posters,
            epf = epf,
            attachments = attachments,
            eventId = event.id
        )
    }

    var ui by mutableStateOf(CreateEventUiState())
        private set

    /**
     * Saves what was typed into one box, and clears that box's error.
     *
     * @param field The box that changed.
     * @param value The new text.
     */
    fun onFieldChange(field: EventField, value: String) {
        val form = ui.form
        val newForm = when (field) {
            EventField.TITLE -> form.copy(title = value)
            EventField.DESCRIPTION -> form.copy(description = value)
            EventField.VENUE -> form.copy(venue = value)
            EventField.START -> form.copy(start = value)
            EventField.END -> form.copy(end = value)
            EventField.CAPACITY -> form.copy(capacity = value)
            EventField.POINTS -> form.copy(points = value)
            EventField.TARGET_PARTICIPANTS -> form.copy(targetParticipants = value)
            EventField.MINIMUM_MINUTES -> form.copy(minimumMinutes = value)
            EventField.CATEGORY -> form.copy(category = value)
            EventField.ACTIVITY_TYPE -> form.copy(activityType = value)
            EventField.EPF -> form
        }
        // Editing a field clears its own error and any old status message.
        ui = ui.copy(form = newForm, errors = ui.errors - field, message = null, submitted = false)
    }

    /**
     * Shows a message on the form, such as a file that could not be read.
     *
     * @param message The message to show.
     */
    fun showMessage(message: String) {
        ui = ui.copy(message = message, submitted = false)
    }

    /**
     * Adds dates to the event, kept in order of start time. A date already added is skipped.
     *
     * @param newSessions The dates picked.
     */
    fun addSessions(newSessions: List<EventSession>) { //date
        val sessions = ui.form.sessions.toMutableList()
        for (newSession in newSessions) {
            if (sessions.contains(newSession)) {
                continue
            }
            var position = 0
            while (position < sessions.size && sessions[position].startTime <= newSession.startTime) {
                position += 1
            }
            sessions.add(position, newSession)
        }
        val errors = ui.errors - EventField.START - EventField.END
        ui = ui.copy(form = ui.form.copy(sessions = sessions), errors = errors, message = null, submitted = false)
    }

    /**
     * Takes a date off the event.
     *
     * @param index The date's place in the list.
     */
    fun removeSession(index: Int) { //date
        if (index < 0 || index >= ui.form.sessions.size) {
            return
        }
        val sessions = ui.form.sessions.toMutableList()
        sessions.removeAt(index)
        ui = ui.copy(form = ui.form.copy(sessions = sessions))
    }

    /**
     * Adds a poster, or shows a message if there are already as many as allowed.
     *
     * @param poster The poster to add.
     */
    fun addPoster(poster: PosterUpload) {
        if (ui.posters.size >= EventMedia.MAXIMUM_POSTERS) {
            showMessage("You can add up to ${EventMedia.MAXIMUM_POSTERS} posters")
            return
        }
        val posters = ui.posters.toMutableList()
        posters.add(poster)
        ui = ui.copy(posters = posters, message = null, submitted = false)
    }

    /**
     * Takes a poster off the event.
     *
     * @param index The poster's place in the list.
     */
    fun removePoster(index: Int) {
        if (index < 0 || index >= ui.posters.size) {
            return
        }
        val posters = ui.posters.toMutableList()
        posters.removeAt(index)
        ui = ui.copy(posters = posters)
    }

    /**
     * Sets the text read out for a poster by screen readers.
     *
     * @param index The poster's place in the list.
     * @param alternativeText The text describing the poster.
     */
    fun setPosterAlternativeText(index: Int, alternativeText: String) {
        if (index < 0 || index >= ui.posters.size) {
            return
        }
        val posters = ui.posters.toMutableList()
        posters[index] = posters[index].copy(alternativeText = alternativeText)
        ui = ui.copy(posters = posters)
    }

    /**
     * Sets or clears the EPF, and clears the EPF error.
     *
     * @param file The EPF, or null to take it off.
     */
    fun setEpf(file: FileUpload?) {
        ui = ui.copy(epf = file, errors = ui.errors - EventField.EPF, message = null, submitted = false)
    }

    /**
     * Adds an attachment to the event.
     *
     * @param file The file to add.
     */
    fun addAttachment(file: FileUpload) {
        val attachments = ui.attachments.toMutableList()
        attachments.add(file)
        ui = ui.copy(attachments = attachments, message = null, submitted = false)
    }

    /**
     * Takes an attachment off the event.
     *
     * @param index The attachment's place in the list.
     */
    fun removeAttachment(index: Int) {
        if (index < 0 || index >= ui.attachments.size) {
            return
        }
        val attachments = ui.attachments.toMutableList()
        attachments.removeAt(index)
        ui = ui.copy(attachments = attachments)
    }

    /**
     * Checks every rule and the EPF, then sends the event for approval.
     * If anything is wrong the errors are shown and nothing is saved. A saved event being edited is saved as pending.
     *
     * @param clubId The club holding the event.
     */
    fun submit(clubId: String) {
        if (ui.isSubmitting) return

        val result = EventForm.readEventFromInput(ui.form)
        val event = result.event
        val errors = linkedMapOf<EventField, String>()
        errors.putAll(result.errors)
        val ruleErrors = EventRules.validate(event)
        for (field in ruleErrors.keys) {
            val message = ruleErrors[field]
            if (message != null && !errors.containsKey(field)) {
                errors[field] = message
            }
        }
        if (ui.epf == null) {
            errors[EventField.EPF] = "Upload the EPF"
        }
        if (errors.isNotEmpty()) {
            ui = ui.copy(errors = errors, message = null, submitted = false)
            return
        }

        val posters = postersWithAlternativeText(event.title)
        val files = filesToSave()

        ui = ui.copy(errors = emptyMap(), isSubmitting = true, message = null, submitted = false)
        val editingId = ui.eventId
        viewModelScope.launch(dispatcher) {
            try {
                if (editingId == null) {
                    create(clubId, event, posters, files)
                } else {
                    saveChangesCall(editingId, clubId, event, posters, files, EventStatus.PENDING)
                }
                ui = CreateEventUiState(submitted = true)
            } catch (e: Exception) {
                print("Error: $e")
                var message = e.message
                if (message == null) {
                    message = "Could not submit the event"
                }
                ui = ui.copy(isSubmitting = false, message = message)
            }
        }
    }

    /**
     * Saves what is filled in so far as a DRAFT. Only the title is needed, the EPF and dates can come later.
     *
     * @param clubId The club the committee member is acting for.
     */
    fun saveDraft(clubId: String) {
        if (ui.isSubmitting) return

        val result = EventForm.readEventFromInput(ui.form)
        val event = result.event
        val errors = linkedMapOf<EventField, String>()
        errors.putAll(result.errors)
        val draftErrors = EventRules.validateDraft(event)
        for (field in draftErrors.keys) {
            val message = draftErrors[field]
            if (message != null && !errors.containsKey(field)) {
                errors[field] = message
            }
        }
        if (errors.isNotEmpty()) {
            ui = ui.copy(errors = errors, message = null, submitted = false, draftSaved = false)
            return
        }

        val posters = postersWithAlternativeText(event.title)
        val files = filesToSave()

        ui = ui.copy(errors = emptyMap(), isSubmitting = true, message = null, submitted = false, draftSaved = false)
        val editingId = ui.eventId
        viewModelScope.launch(dispatcher) {
            try {
                if (editingId == null) {
                    saveDraftCall(clubId, event, posters, files)
                } else {
                    saveChangesCall(editingId, clubId, event, posters, files, EventStatus.DRAFT)
                }
                ui = CreateEventUiState(draftSaved = true)
            } catch (e: Exception) {
                print("Error: $e")
                var message = e.message
                if (message == null) {
                    message = "Could not save the draft"
                }
                ui = ui.copy(isSubmitting = false, message = message)
            }
        }
    }

    // Posters with no alternative text get the default one
    private fun postersWithAlternativeText(eventTitle: String): List<PosterUpload> {
        val posters = mutableListOf<PosterUpload>()
        for (index in ui.posters.indices) {
            val poster = ui.posters[index]
            var alternativeText = poster.alternativeText.trim()
            if (alternativeText.isEmpty()) {
                alternativeText = EventMedia.defaultAlternativeText(eventTitle, index + 1)
            }
            posters.add(poster.copy(alternativeText = alternativeText))
        }
        return posters
    }

    // The EPF first, if there is one, then the attachments
    private fun filesToSave(): List<FileUpload> {
        val files = mutableListOf<FileUpload>()
        val epf = ui.epf
        if (epf != null) {
            files.add(epf)
        }
        files.addAll(ui.attachments)
        return files
    }
}

// ---------- Page ----------


/**
 * The Create Event form: posters, title, dates, venue, Scpd, description, sign-up numbers, category,
 * activity type, EPF and attachments, with Submit and Save Draft. It only draws the form, CreateEventViewModel keeps it.
 *
 * @param state What is filled in, the errors and whether it is saving.
 * @param onChange Called with the box that changed and its new text.
 * @param onSubmit Called when Submit is tapped.
 * @param modifier Layout changes from the caller.
 * @param onSaveDraft Called when Save Draft is tapped.
 * @param status The saved event's status, or null for a new event.
 * @param adminComment The admin's comment on a denied event, shown if there is one.
 * @param canCancelEvent Whether Cancel event is shown.
 * @param onCancelEvent Called when Cancel event is tapped.
 * @param onDeleteDraft Called when Delete draft is tapped.
 * @param clubName The club's name, shown under the title.
 * @param onBack Called when Back is tapped.
 * @param onAddPoster Called when Add poster is tapped.
 * @param onRemovePoster Called with the place of the poster to take off.
 * @param onPosterAlternativeTextChange Called with a poster's place and its new alternative text.
 * @param onPickEpf Called when the EPF upload is tapped.
 * @param onRemoveEpf Called when the EPF is taken off.
 * @param onAddAttachment Called when Add attachment is tapped.
 * @param onRemoveAttachment Called with the place of the attachment to take off.
 * @param onAddSessions Called with the dates picked in the date popup.
 * @param onRemoveSession Called with the place of the date to take off.
 */
@Composable
fun CreateEventPage(
    state: CreateEventUiState,
    onChange: (EventField, String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    onSaveDraft: () -> Unit = {},
    status: EventStatus? = null,
    adminComment: String? = null,
    canCancelEvent: Boolean = false,
    onCancelEvent: () -> Unit = {},
    onDeleteDraft: () -> Unit = {},
    clubName: String = "",
    onBack: () -> Unit = {},
    onAddPoster: () -> Unit = {},
    onRemovePoster: (Int) -> Unit = {},
    onPosterAlternativeTextChange: (Int, String) -> Unit = { _, _ -> },
    onPickEpf: () -> Unit = {},
    onRemoveEpf: () -> Unit = {},
    onAddAttachment: () -> Unit = {},
    onRemoveAttachment: (Int) -> Unit = {},
    onAddSessions: (List<EventSession>) -> Unit = {},
    onRemoveSession: (Int) -> Unit = {},
    clubChoices: Map<String, String> = emptyMap(),
    selectedClubId: String? = null,
    onClubSelected: (String) -> Unit = {}
) {
    var posterIndex by remember { mutableIntStateOf(0) }
    var showFull by remember { mutableStateOf(false) }
    var addDate by remember { mutableStateOf(false) }
    var venueIsOther by remember { mutableStateOf(false) }
    var askToCancel by remember { mutableStateOf(false) }
    var askToDelete by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val options = remember { EventOptions.load(context) }

    var shownIndex = posterIndex
    if (shownIndex > state.posters.size - 1) {
        shownIndex = state.posters.size - 1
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
            // A saved event shows where it is in the approval, a new one has no status yet
            if (status != null) {
                StatusBanner(status = status, adminComment = adminComment)
                Spacer(Modifier.height(16.dp))
            }
            PosterCarousel(
                posters = state.posters,
                index = shownIndex,
                onIndexChange = { newIndex -> posterIndex = newIndex },
                onPosterClick = { showFull = true }
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.posters.isNotEmpty()) {
                    RemoveButton(text = "Remove", onClick = { onRemovePoster(shownIndex) })
                    Spacer(Modifier.width(8.dp))
                }
                AddButton(
                    text = "Add Poster",
                    icon = R.drawable.icon_document_add,
                    onClick = onAddPoster,
                    enabled = state.posters.size < EventMedia.MAXIMUM_POSTERS
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Image or PDF, ${EventMedia.MAXIMUM_POSTERS} posters at most",
                style = HintStyle,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
            if (state.posters.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.posters[shownIndex].alternativeText,
                    onValueChange = { newText -> onPosterAlternativeTextChange(shownIndex, newText) },
                    label = { Text("Poster Description for screen readers") },
                    textStyle = BodyStyle,
                    colors = boxColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(20.dp))

            DetailRow("Title", state.errors[EventField.TITLE], required = true) {
                UnderlineField(
                    value = state.form.title,
                    onValueChange = { newValue -> onChange(EventField.TITLE, newValue) },
                    placeholder = "Event title",
                    isError = state.errors.containsKey(EventField.TITLE),
                    textStyle = BodyStyle
                )
            }
            Spacer(Modifier.height(12.dp))
            if (clubChoices.size > 1) {
                Text("Organising club", style = LabelStyle)
                Column {
                    clubChoices.forEach { (id, name) ->
                        FilterChip(
                            selected = selectedClubId == id,
                            onClick = { onClubSelected(id) },
                            enabled = !state.isSubmitting,
                            label = { ClubRow(name) }
                        )
                    }
                }
            } else {
                ClubRow(clubName)
            }

            SectionDivider()

            var dateError = state.errors[EventField.START]
            if (dateError == null) {
                dateError = state.errors[EventField.END]
            }
            DetailRow("Date, Time", dateError, required = true) {
                Column {
                    SessionList(sessions = state.form.sessions, onRemove = onRemoveSession)
                    Spacer(Modifier.height(8.dp))
                    AddButton(text = "Add Date", icon = R.drawable.icon_calander, onClick = { addDate = true })
                }
            }
            val venueOptions = options.venues.toMutableList()
            if (!venueOptions.contains(OTHER)) {
                venueOptions.add(OTHER)
            }
            var showVenueBox = venueIsOther
            if (state.form.venue.isNotBlank() && !options.venues.contains(state.form.venue)) {
                showVenueBox = true
            }
            var shownVenue = state.form.venue
            if (showVenueBox) {
                shownVenue = OTHER
            }
            DetailRow("Venue", state.errors[EventField.VENUE], required = true) {
                Column {
                    SearchableDropdown(
                        value = shownVenue,
                        options = venueOptions,
                        placeholder = "Search venues",
                        onSelect = { picked ->
                            if (picked == OTHER) {
                                venueIsOther = true
                                onChange(EventField.VENUE, "")
                            } else {
                                venueIsOther = false
                                onChange(EventField.VENUE, picked)
                            }
                        },
                        isError = state.errors.containsKey(EventField.VENUE),
                        textStyle = BodyStyle
                    )
                    if (showVenueBox) {
                        Spacer(Modifier.height(8.dp))
                        UnderlineField(
                            value = state.form.venue,
                            onValueChange = { newValue -> onChange(EventField.VENUE, newValue) },
                            placeholder = "Type the venue",
                            isError = state.errors.containsKey(EventField.VENUE),
                            textStyle = BodyStyle
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
            DetailRow("Scpd", state.errors[EventField.POINTS]) {
                UnderlineField(
                    value = state.form.points,
                    onValueChange = { newValue -> onChange(EventField.POINTS, newValue) },
                    placeholder = "0",
                    keyboardType = KeyboardType.Number,
                    isError = state.errors.containsKey(EventField.POINTS),
                    textStyle = BodyStyle
                )
            }

            SectionDivider()

            OutlinedTextField(
                value = state.form.description,
                onValueChange = { newValue -> onChange(EventField.DESCRIPTION, newValue) },
                label = { Text("Description") },
                minLines = 5,
                textStyle = BodyStyle,
                colors = boxColors(),
                modifier = Modifier.fillMaxWidth()
            )

            SectionDivider(color = Navy)

            ClubViewRow("Target Participants", state.errors[EventField.TARGET_PARTICIPANTS], required = true) {
                UnderlineField(
                    value = state.form.targetParticipants,
                    onValueChange = { newValue -> onChange(EventField.TARGET_PARTICIPANTS, newValue) },
                    placeholder = "40",
                    keyboardType = KeyboardType.Number,
                    isError = state.errors.containsKey(EventField.TARGET_PARTICIPANTS),
                    textStyle = BodyStyle
                )
            }
            ClubViewRow("Minimum Stay (minutes)", state.errors[EventField.MINIMUM_MINUTES]) {
                UnderlineField(
                    value = state.form.minimumMinutes,
                    onValueChange = { newValue -> onChange(EventField.MINIMUM_MINUTES, newValue) },
                    placeholder = EventRules.DEFAULT_MINIMUM_MINUTES.toString(),
                    keyboardType = KeyboardType.Number,
                    isError = state.errors.containsKey(EventField.MINIMUM_MINUTES),
                    textStyle = BodyStyle
                )
            }
            ClubViewRow("Maximum Sign Up", state.errors[EventField.CAPACITY]) {
                UnderlineField(
                    value = state.form.capacity,
                    onValueChange = { newValue -> onChange(EventField.CAPACITY, newValue) },
                    placeholder = "No limit",
                    keyboardType = KeyboardType.Number,
                    isError = state.errors.containsKey(EventField.CAPACITY),
                    textStyle = BodyStyle
                )
            }

            SectionDivider()

            ClubViewRow("Category", state.errors[EventField.CATEGORY], required = true) {
                SearchableDropdown(
                    value = state.form.category,
                    options = options.categories,
                    placeholder = "Search",
                    onSelect = { picked -> onChange(EventField.CATEGORY, picked) },
                    isError = state.errors.containsKey(EventField.CATEGORY),
                    textStyle = BodyStyle
                )
            }
            ClubViewRow("Activity Type", state.errors[EventField.ACTIVITY_TYPE], required = true) {
                SearchableDropdown(
                    value = state.form.activityType,
                    options = options.activityTypes,
                    placeholder = "Search",
                    onSelect = { picked -> onChange(EventField.ACTIVITY_TYPE, picked) },
                    isError = state.errors.containsKey(EventField.ACTIVITY_TYPE),
                    textStyle = BodyStyle
                )
            }

            SectionDivider()

            FileSection(title = "Upload EPF", required = true, error = state.errors[EventField.EPF]) {
                val epf = state.epf
                if (epf == null) {
                    AddButton(text = "Upload EPF", icon = R.drawable.icon_document_add, onClick = onPickEpf)
                } else {
                    Documents(epf, onRemove = onRemoveEpf)
                }
            }
            Spacer(Modifier.height(16.dp))
            FileSection(title = "Additional Attachments") {
                for (index in state.attachments.indices) {
                    val file = state.attachments[index]
                    Documents(file, onRemove = { onRemoveAttachment(index) })
                    Spacer(Modifier.height(8.dp))
                }
                AddButton(text = "Add Attachments", icon = R.drawable.icon_document_add, onClick = onAddAttachment)
            }

            SectionDivider()

            val message = state.message
            if (message != null) {
                Text(message, style = ErrorStyle, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
            }
            if (state.submitted) {
                Text("Submitted for approval. Status: Pending approval.", style = BodyStyle, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
            }

            // New event: Submit. Draft: Submit for approval. Pending: Save changes.
            var submitText = "Submit"
            if (status == EventStatus.DRAFT) {
                submitText = "Submit for approval"
            } else if (status == EventStatus.PENDING || status == EventStatus.REJECTED) {
                submitText = "Resubmit"
            }
            if (state.isSubmitting) {
                submitText = "Saving..."
            }
            PillButton(text = submitText, onClick = onSubmit, enabled = !state.isSubmitting)

            // A new event, a draft or a pending event can be saved as a draft. A pending event goes back to Drafts
            // until it is submitted again, and it can only be changed while the admin has not decided on it
            if (status == null || status == EventStatus.DRAFT || status == EventStatus.PENDING) {
                Spacer(Modifier.height(12.dp))
                PillButton(text = "Save as draft", onClick = onSaveDraft, enabled = !state.isSubmitting)
            }
            if (canCancelEvent) {
                Spacer(Modifier.height(12.dp))
                RemoveButton(text = "Cancel event", onClick = { askToCancel = true })
            }
            if (status != null && EventRules.canDelete(status)) {
                Spacer(Modifier.height(12.dp))
                RemoveButton(text = "Delete draft", onClick = { askToDelete = true })
            }
            Spacer(Modifier.height(24.dp))
        }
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

    if (askToDelete) {
        DeleteDraftDialog(
            onConfirm = {
                askToDelete = false
                onDeleteDraft()
            },
            onDismiss = { askToDelete = false }
        )
    }

    if (showFull && state.posters.isNotEmpty()) {
        PosterFullScreen(state.posters[shownIndex], onClose = { showFull = false })
    }

    if (addDate) {
        AddDatePopup(
            onPicked = { newSession ->
                onAddSessions(listOf(newSession))
                addDate = false
            },
            onDismiss = { addDate = false }
        )
    }
}

// A text box with only a line under it, used for most of the form's boxes
@Composable
private fun UnderlineField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    isError: Boolean = false,
    trailing: @Composable (() -> Unit)? = null
) {
    var lineColor = LightBlue
    if (isError) {
        lineColor = Red
    }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = textStyle,
        cursorBrush = SolidColor(Navy),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { innerField ->
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (prefix != null) {
                        Text("$prefix ", style = textStyle)
                    }
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty()) {
                            Text(placeholder, style = HintStyle)
                        }
                        innerField()
                    }
                    if (trailing != null) {
                        trailing()
                    }
                }
                Spacer(Modifier.height(4.dp))
                HorizontalDivider(thickness = 1.dp, color = lineColor)
            }
        }
    )
}

private const val OTHER = "Other"

// A box that shows a list to pick from, narrowed down by what is typed (venue, category, activity type)
@Composable
private fun SearchableDropdown(
    value: String,
    options: List<String>,
    placeholder: String,
    onSelect: (String) -> Unit,
    textStyle: TextStyle,
    isError: Boolean = false
) {
    var expanded by remember { mutableStateOf(false) }
    var search by remember(value) { mutableStateOf(value) }

    val matches = mutableListOf<String>()
    val searchText = search.trim()
    for (option in options) {
        if (searchText.isEmpty() || searchText == value || option.contains(searchText, ignoreCase = true)) {
            matches.add(option)
        }
    }

    Box {
        UnderlineField(
            value = search,
            onValueChange = { newText ->
                search = newText
                expanded = true
            },
            placeholder = placeholder,
            textStyle = textStyle,
            isError = isError,
            modifier = Modifier.onFocusChanged { focusState ->
                if (focusState.isFocused) {
                    expanded = true
                }
            },
            trailing = {
                Icon(
                    painter = painterResource(R.drawable.icon_arrowdown),
                    contentDescription = "Show choices",
                    modifier = Modifier
                        .size(28.dp)
                        .padding(6.dp)
                        .clickable { expanded = !expanded },
                    tint = Black
                )
            }
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
                search = value
            },
            containerColor = White,
            properties = PopupProperties(focusable = false),
            modifier = Modifier.heightIn(max = 240.dp)
        ) {
            if (matches.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("No match", style = HintStyle) },
                    onClick = {},
                    enabled = false
                )
            }
            for (option in matches) {
                DropdownMenuItem(
                    text = { Text(option, style = BodyStyle) },
                    onClick = {
                        onSelect(option)
                        search = option
                        expanded = false
                    }
                )
            }
        }
    }
}

// The event's dates, each with a cross to take it off
@Composable
private fun SessionList(sessions: List<EventSession>, onRemove: (Int) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (sessions.isEmpty()) {
            Text("No dates yet", style = HintStyle)
        }
        for (index in sessions.indices) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    Format.formatSession(sessions[index]),
                    style = BodyStyle,
                    modifier = Modifier.weight(1f)
                )
                CrossButton(description = "Remove date", onClick = { onRemove(index) })
            }
        }
    }
}

// The popup for adding a date: a day, a start time and an end time
@Composable
private fun AddDatePopup(onPicked: (EventSession) -> Unit, onDismiss: () -> Unit) {
    var startDay by remember { mutableStateOf<Long?>(null) }
    var endDay by remember { mutableStateOf<Long?>(null) }
    var startHour by remember { mutableIntStateOf(9) }
    var startMinute by remember { mutableIntStateOf(0) }
    var endHour by remember { mutableIntStateOf(10) }
    var endMinute by remember { mutableIntStateOf(0) }
    var pickingStartDay by remember { mutableStateOf(false) }
    var pickingEndDay by remember { mutableStateOf(false) }

    var session: EventSession? = null
    var error: String? = null
    val pickedStartDay = startDay
    if (pickedStartDay == null) {
        error = "Pick a start date"
    } else {
        var lastDay = pickedStartDay
        val pickedEndDay = endDay
        if (pickedEndDay != null) {
            lastDay = pickedEndDay
        }
        session = EventForm.makeSession(
            pickedStartDay,
            startHour * 60 + startMinute,
            lastDay,
            endHour * 60 + endMinute
        )
        if (session == null) {
            error = "Pick a start date"
        } else if (session.endTime <= session.startTime) {
            error = "End must be after the start"
        }
    }
    val errorMessage = error
    val newSession = session

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = White,
        title = { Text("Add Date", style = DialogTitleStyle) },
        text = {
            Column {
                DateTimeRow(
                    label = "Start date",
                    day = startDay,
                    dayPlaceholder = "Pick date",
                    hour = startHour,
                    minute = startMinute,
                    onDayClick = { pickingStartDay = true },
                    onHourPick = { hour -> startHour = hour },
                    onMinutePick = { minute -> startMinute = minute }
                )
                Spacer(Modifier.height(16.dp))
                DateTimeRow(
                    label = "End date",
                    day = endDay,
                    dayPlaceholder = "Same day",
                    hour = endHour,
                    minute = endMinute,
                    onDayClick = { pickingEndDay = true },
                    onHourPick = { hour -> endHour = hour },
                    onMinutePick = { minute -> endMinute = minute }
                )
                if (errorMessage != null && pickedStartDay != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(errorMessage, style = ErrorStyle)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (newSession != null) {
                        onPicked(newSession)
                    }
                },
                enabled = errorMessage == null
            ) { Text("Add", style = ButtonTextStyle) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", style = ButtonTextStyle) }
        }
    )

    if (pickingStartDay) {
        DayPickerDialog(
            onPicked = { day ->
                startDay = day
                pickingStartDay = false
            },
            onDismiss = { pickingStartDay = false }
        )
    }
    if (pickingEndDay) {
        DayPickerDialog(
            onPicked = { day ->
                endDay = day
                pickingEndDay = false
            },
            onDismiss = { pickingEndDay = false }
        )
    }
}

// One row of the date popup: its label, the day, and the hour and minute to pick
@Composable
private fun DateTimeRow(
    label: String,
    day: Long?,
    dayPlaceholder: String,
    hour: Int,
    minute: Int,
    onDayClick: () -> Unit,
    onHourPick: (Int) -> Unit,
    onMinutePick: (Int) -> Unit
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = LabelStyle, modifier = Modifier.width(DATE_BOX_WIDTH))
            Spacer(Modifier.width(12.dp))
            Text("Time", style = LabelStyle)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            var dayText = dayPlaceholder
            var dayStyle = HintStyle
            if (day != null) {
                dayText = Format.formatDay(day)
                dayStyle = BodyStyle
            }
            PickerBox(text = dayText, style = dayStyle, width = DATE_BOX_WIDTH, onClick = onDayClick)
            Spacer(Modifier.width(12.dp))
            NumberDropdown(value = hour, count = 24, onPick = onHourPick)
            Text(" : ", style = BodyStyle)
            NumberDropdown(value = minute, count = 60, onPick = onMinutePick)
        }
    }
}

private val DATE_BOX_WIDTH = 120.dp

// A box showing a picked value that opens a picker when tapped
@Composable
private fun PickerBox(text: String, style: TextStyle, width: Dp, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(width)
            .border(1.dp, Black, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = style, maxLines = 1)
    }
}

// A list of numbers from 0 to count - 1, for picking the hour or minute
@Composable
private fun NumberDropdown(value: Int, count: Int, onPick: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        PickerBox(
            text = EventForm.isTwoDigit(value),
            style = BodyStyle,
            width = 52.dp,
            onClick = { expanded = true }
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = White,
            modifier = Modifier.heightIn(max = 240.dp)
        ) {
            for (number in 0 until count) {
                DropdownMenuItem(
                    text = { Text(EventForm.isTwoDigit(number), style = BodyStyle) },
                    onClick = {
                        onPick(number)
                        expanded = false
                    }
                )
            }
        }
    }
}

// The calendar popup for picking the day of a date
@Composable
private fun DayPickerDialog(onPicked: (Long) -> Unit, onDismiss: () -> Unit) {
    val dayState = rememberDatePickerState()
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val day = dayState.selectedDateMillis
                    if (day != null) {
                        onPicked(day)
                    }
                },
                enabled = dayState.selectedDateMillis != null
            ) { Text("OK", style = ButtonTextStyle) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", style = ButtonTextStyle) }
        }
    ) {
        DatePicker(
            state = dayState,
            headline = {
                var headlineText = "Pick a date"
                val selectedDay = dayState.selectedDateMillis
                if (selectedDay != null) {
                    headlineText = Format.formatDay(selectedDay)
                }
                Text(
                    headlineText,
                    style = DialogDateStyle,
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 12.dp)
                )
            },
            showModeToggle = false
        )
    }
}

// A titled part of the form for uploads (EPF, attachments), with its error under it
@Composable
private fun FileSection(
    title: String,
    required: Boolean = false,
    error: String? = null,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row{
            Text(labelText(title, required), style = SmallTitleStyle)

        }
        Spacer(Modifier.height(10.dp))
        content()
        ErrorText(error)
    }
}

// One uploaded file's name with a cross to take it off
@Composable
private fun Documents(file: FileUpload, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, LightBlue, RoundedCornerShape(12.dp))
            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            file.name,
            style = BodyStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        CrossButton(description = "Remove " + file.name, onClick = onRemove)
    }
}

// Shows why a file could not be added, or a general message if there is no reason
private fun showFileError(viewModel: CreateEventViewModel, error: String?) {
    if (error == null) {
        viewModel.showMessage("Could not read the file")
    } else {
        viewModel.showMessage(error)
    }
}

/**
 * Opens the form for a new event, or loads a saved event's posters and files into it for editing.
 * Picks posters and files from the phone, and saves Submit, Save Draft, Cancel event and Delete draft to Firestore.
 *
 * @param modifier Layout changes from the caller.
 * @param clubId The club the committee member is acting for.
 * @param onBack Called when Back is tapped.
 * @param onSubmitted Called after the event is sent for approval.
 * @param onDraftSaved Called after the draft is saved.
 * @param event The saved event to edit, or null for a new event.
 * @param onCancelled Called after the event is cancelled.
 * @param onDeleted Called after the draft is deleted.
 */
@Composable
fun CreateEventPageFirebase(
    modifier: Modifier = Modifier,
    clubId: String? = null,
    onBack: () -> Unit = {},
    onSubmitted: () -> Unit = {},
    onDraftSaved: () -> Unit = {},
    event: Event? = null,
    onCancelled: () -> Unit = {},
    onDeleted: () -> Unit = {}
) {
    val inPreviewPane = LocalInspectionMode.current
    val viewModel = remember { CreateEventViewModel() }
    var clubName by remember { mutableStateOf("") }
    var clubChoices by remember(clubId, event?.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var selectedClubId by remember(clubId, event?.id) { mutableStateOf(event?.clubId ?: clubId) }
    var loadingEvent by remember { mutableStateOf(event != null) }
    val actionScope = rememberCoroutineScope()

    // Editing a saved event, fill the form with its details, posters and files
    LaunchedEffect(event) {
        if (event == null || inPreviewPane) {
            loadingEvent = false
            return@LaunchedEffect
        }
        loadingEvent = true
        var posters = listOf<PosterUpload>()
        var files = listOf<FileUpload>()
        var error: String? = null
        try {
            posters = EventManager.getPosters(event.id)
            files = EventManager.getFiles(event.id)
        } catch (e: Exception) {
            print("Error: $e")
            error = e.message
        }
        viewModel.loadEvent(event, posters, files)
        if (error != null) {
            viewModel.showMessage(error)
        }
        loadingEvent = false
    }

    // Once the event is saved as PENDING, leave for the Events page where it shows under Pending Approval
    LaunchedEffect(viewModel.ui.submitted) {
        if (viewModel.ui.submitted) {
            onSubmitted()
        }
    }

    // Once the draft is saved, leave for the Events page where it shows under Drafts
    LaunchedEffect(viewModel.ui.draftSaved) {
        if (viewModel.ui.draftSaved) {
            onDraftSaved()
        }
    }

    // Only offer clubs where the signed-in user has a committee membership.
    // Existing events retain their original organising club.
    LaunchedEffect(clubId, event?.id) {
        if (inPreviewPane) return@LaunchedEffect
        try {
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            val ids = if (event != null) listOf(event.clubId) else if (uid != null) {
                MembershipManager.getCommitteeClubs(uid).map { it.clubId }.distinct()
            } else emptyList()
            val names = linkedMapOf<String, String>()
            for (id in ids) {
                names[id] = ClubManager.getClub(id)?.name?.takeIf { it.isNotBlank() } ?: id
            }
            clubChoices = names
            if (!names.containsKey(selectedClubId ?: "")) selectedClubId = ids.firstOrNull()
        } catch (e: Exception) {
            viewModel.showMessage(e.message ?: "Could not load organising clubs")
        }
    }
    LaunchedEffect(selectedClubId, clubChoices) {
        clubName = clubChoices[selectedClubId ?: ""] ?: ""
    }

    var pickPoster: () -> Unit = {}
    var pickEpf: () -> Unit = {}
    var pickAttachment: () -> Unit = {}

    if (!inPreviewPane) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()

        val posterLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    val result = withContext(Dispatchers.Default) { EventMedia.posterFromUri(context, uri) }
                    val poster = result.poster
                    val error = result.error
                    if (poster != null) {
                        viewModel.addPoster(poster)
                    } else if (error != null) {
                        viewModel.showMessage(error)
                    } else {
                        viewModel.showMessage("Could not use this file, try another image or PDF")
                    }
                }
            }
        }
        pickPoster = {
            posterLauncher.launch(arrayOf("image/*", "application/pdf"))
        }

        val epfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    val result = withContext(Dispatchers.IO) { EventMedia.fileFromUri(context, uri, FileKind.EPF) }
                    val file = result.file
                    if (file == null) {
                        showFileError(viewModel, result.error)
                    } else {
                        viewModel.setEpf(file)
                    }
                }
            }
        }
        pickEpf = { epfLauncher.launch(arrayOf("application/pdf")) }

        val attachmentLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenMultipleDocuments()
        ) { uris ->
            scope.launch {
                for (uri in uris) {
                    val result = withContext(Dispatchers.IO) {
                        EventMedia.fileFromUri(context, uri, FileKind.ATTACHMENT)
                    }
                    val file = result.file
                    if (file == null) {
                        showFileError(viewModel, result.error)
                    } else {
                        viewModel.addAttachment(file)
                    }
                }
            }
        }
        pickAttachment = { attachmentLauncher.launch(arrayOf("*/*")) }
    }

    // A saved event shows its status and comment at the top of the form
    var eventStatus: EventStatus? = null
    var eventComment: String? = null
    var eventCanBeCancelled = false
    if (event != null) {
        eventStatus = event.status
        eventComment = event.rejectionReason
        // An event that is over can not be cancelled
        eventCanBeCancelled = EventRules.canCancelEvent(event, System.currentTimeMillis())
    }

    Box(modifier.fillMaxSize()) {
        CreateEventPage(
            state = viewModel.ui,
            onChange = viewModel::onFieldChange,
            onSubmit = {
                val selected = selectedClubId
                if (selected == null || selected !in clubChoices.keys) {
                    viewModel.showMessage("Select an organising club first")
                } else {
                    viewModel.submit(selected)
                }
            },
            onSaveDraft = {
                val selected = selectedClubId
                if (selected == null || selected !in clubChoices.keys) {
                    viewModel.showMessage("Select an organising club first")
                } else {
                    viewModel.saveDraft(selected)
                }
            },
            status = eventStatus,
            adminComment = eventComment,
            canCancelEvent = eventCanBeCancelled,
            onCancelEvent = {
                if (event != null) {
                    actionScope.launch {
                        try {
                            EventManager.cancelEvent(event.id)
                            onCancelled()
                        } catch (e: Exception) {
                            print("Error: $e")
                            var error = e.message
                            if (error == null) {
                                error = "Could not cancel the event"
                            }
                            viewModel.showMessage(error)
                        }
                    }
                }
            },
            onDeleteDraft = {
                if (event != null) {
                    actionScope.launch {
                        try {
                            EventManager.deleteDraft(event.id)
                            onDeleted()
                        } catch (e: Exception) {
                            print("Error: $e")
                            var error = e.message
                            if (error == null) {
                                error = "Could not delete the draft"
                            }
                            viewModel.showMessage(error)
                        }
                    }
                }
            },
            clubName = clubName,
            clubChoices = clubChoices,
            selectedClubId = selectedClubId,
            onClubSelected = { selectedClubId = it },
            onBack = onBack,
            onAddPoster = pickPoster,
            onRemovePoster = viewModel::removePoster,
            onPosterAlternativeTextChange = viewModel::setPosterAlternativeText,
            onPickEpf = pickEpf,
            onRemoveEpf = { viewModel.setEpf(null) },
            onAddAttachment = pickAttachment,
            onRemoveAttachment = viewModel::removeAttachment,
            onAddSessions = viewModel::addSessions,
            onRemoveSession = viewModel::removeSession
        )

        DelayedLoading(isLoading = loadingEvent)
    }
}

@Preview(showSystemUi = true)
@Composable
fun CreateEventPagePreview() {
    MyApplicationTheme { CreateEventPageFirebase() }
}

@Preview(showSystemUi = true)
@Composable
fun CreateEventPageBlankPreview() {
    MyApplicationTheme { CreateEventPage(CreateEventUiState(), { _, _ -> }, {}) }
}

@Preview(showSystemUi = true)
@Composable
fun CreateEventPageErrorsPreview() {
    val state = CreateEventUiState(
        form = EventFormInput(title = "", venue = "Hall A", capacity = "0"),
        errors = mapOf(
            EventField.TITLE to "Title is required",
            EventField.START to "Add at least one date",
            EventField.CAPACITY to "Capacity must be a whole number from 1 to 1000",
            EventField.TARGET_PARTICIPANTS to "Target participants is required",
            EventField.CATEGORY to "Pick a category",
            EventField.ACTIVITY_TYPE to "Pick an activity type",
            EventField.EPF to "Upload the EPF"
        )
    )
    MyApplicationTheme { CreateEventPage(state, { _, _ -> }, {}) }
}

@Preview(showSystemUi = true)
@Composable
fun CreateEventPageSubmittedPreview() {
    MyApplicationTheme { CreateEventPage(CreateEventUiState(submitted = true), { _, _ -> }, {}) }
}

@Preview(name = "Create event - filled", showBackground = true, heightDp = 2000)
@Composable
fun CreateEventPageFilledPreview() {
    val context = LocalContext.current
    val righteous = ResourcesCompat.getFont(context, R.font.righteous)

    val sessions = mutableListOf<EventSession>()
    val firstStart = Format.toFormattedDate("2026-10-24 12:00")
    val firstEnd = Format.toFormattedDate("2026-10-24 13:00")
    val secondStart = Format.toFormattedDate("2026-10-25 21:00")
    val secondEnd = Format.toFormattedDate("2026-10-25 23:00")
    if (firstStart != null && firstEnd != null && secondStart != null && secondEnd != null) {
        sessions.add(EventSession(firstStart, firstEnd))
        sessions.add(EventSession(secondStart, secondEnd))
    }

    val state = CreateEventUiState(
        form = EventFormInput(
            title = "Music Festival",
            description = "A whole new world is waiting for you. Step into a realm where magic meets melody!",
            venue = "F3C09",
            sessions = sessions,
            capacity = "100",
            points = "2",
            targetParticipants = "50",
            category = "Entertainment",
            activityType = "Festival"
        ),
        posters = listOf(
            samplePoster("MUSIC", LightBlue.toArgb(), Navy.toArgb(), righteous),
            samplePoster("FESTIVAL", Navy.toArgb(), White.toArgb(), righteous)
        ),
        epf = FileUpload(FileKind.EPF, "EPF_MusicFestival.pdf", "application/pdf", ""),
        attachments = listOf(
            FileUpload(FileKind.ATTACHMENT, "Budget.xlsx", "application/vnd.ms-excel", "")
        )
    )
    MyApplicationTheme {
        CreateEventPage(state, { _, _ -> }, {}, clubName = "Music Society")
    }
}

@Preview(name = "Create event - other venue", showBackground = true, heightDp = 1200)
@Composable
fun CreateEventPageOtherVenuePreview() {
    val state = CreateEventUiState(
        form = EventFormInput(
            title = "Rooftop Movie Night",
            venue = "Rooftop Garden, Block F",
            capacity = "60",
            targetParticipants = "40",
            category = "Entertainment",
            activityType = "Social Gathering"
        )
    )
    MyApplicationTheme {
        CreateEventPage(state, { _, _ -> }, {}, clubName = "Film Society")
    }
}
