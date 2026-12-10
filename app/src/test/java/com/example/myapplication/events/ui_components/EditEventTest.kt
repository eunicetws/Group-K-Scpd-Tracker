package com.example.myapplication.events.ui_components

import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventField
import com.example.myapplication.events.properties.EventSession
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.FileKind
import com.example.myapplication.events.properties.FileUpload
import com.example.myapplication.events.properties.NewEvent
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.ui.events.component.CreateEventCall
import com.example.myapplication.ui.events.component.CreateEventViewModel
import com.example.myapplication.ui.events.component.SaveChangesCall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import kotlinx.coroutines.Dispatchers
import org.junit.Test
import kotlinx.coroutines.CompletableDeferred

// Editing a saved draft or pending event instead of creating a new one
class EditEventTest {

    // Remembers what the view model sent when it saved changes
    private class FakeSaveChanges {
        var calls = 0
        var eventId: String? = null
        var clubId: String? = null
        var status: EventStatus? = null
        var posters: List<PosterUpload> = emptyList()
        var files: List<FileUpload> = emptyList()
        var pending: CompletableDeferred<String>? = null

        val call: SaveChangesCall = { id, club, _: NewEvent, savedPosters, savedFiles, savedStatus ->
            calls++
            eventId = id
            clubId = club
            status = savedStatus
            posters = savedPosters
            files = savedFiles
            val answer = CompletableDeferred<String>()
            pending = answer
            answer.await()
        }

        // Finishes the waiting call: success gives back the id, failure throws with the message
        fun answer(success: Boolean, message: String?) {
            val waiting = pending
            if (waiting == null) {
                return
            }
            if (success) {
                var id = message
                if (id == null) {
                    id = "event"
                }
                waiting.complete(id)
            } else {
                waiting.completeExceptionally(Exception(message))
            }
        }
    }

    // Counts the calls that should not happen while editing
    private var createCalls = 0
    private var draftCalls = 0
    private val createCall: CreateEventCall = { _, _, _, _ ->
        createCalls++
        "event"
    }
    private val draftCall: CreateEventCall = { _, _, _, _ ->
        draftCalls++
        "event"
    }

    private val fakeSave = FakeSaveChanges()
    private val viewModel = CreateEventViewModel(createCall)

    init {
        viewModel.dispatcher = Dispatchers.Unconfined
        viewModel.saveDraftCall = draftCall
        viewModel.saveChangesCall = fakeSave.call
    }

    // Far-future dates so the test does not depend on today's date
    private val futureSession = EventSession(4_000_000_000_000L, 4_000_003_600_000L)

    private val epf = FileUpload(FileKind.EPF, "epf.pdf", "application/pdf", "abc")
    private val attachment = FileUpload(FileKind.ATTACHMENT, "budget.pdf", "application/pdf", "def")
    private val poster = PosterUpload("https://example.com/poster.jpg", "Jazz poster")

    private fun savedEvent(status: EventStatus): Event {
        return Event(
            id = "event1",
            clubId = "club1",
            title = "Jazz Night",
            venue = "F3C09",
            sessions = listOf(futureSession),
            startTime = futureSession.startTime,
            endTime = futureSession.endTime,
            capacity = 50,
            pointsRequested = 2,
            targetParticipants = 40,
            category = "Music",
            activityType = "Festive",
            status = status
        )
    }

    // ---------- loadEvent ----------

    @Test
    fun loadEvent_fillsTheFormAndKeepsTheEventId() {
        viewModel.loadEvent(savedEvent(EventStatus.DRAFT), listOf(poster), listOf(epf))

        assertEquals("event1", viewModel.ui.eventId)
        assertEquals("Jazz Night", viewModel.ui.form.title)
        assertEquals("50", viewModel.ui.form.capacity)
        assertEquals(listOf(futureSession), viewModel.ui.form.sessions)
        assertEquals(listOf(poster), viewModel.ui.posters)
    }

    @Test
    fun loadEvent_splitsTheEpfFromTheAttachments() {
        viewModel.loadEvent(savedEvent(EventStatus.DRAFT), emptyList(), listOf(attachment, epf))

        assertEquals(epf, viewModel.ui.epf)
        assertEquals(listOf(attachment), viewModel.ui.attachments)
    }

    @Test
    fun loadEvent_withoutAnEpf_hasNoEpf() {
        viewModel.loadEvent(savedEvent(EventStatus.DRAFT), emptyList(), listOf(attachment))

        assertNull(viewModel.ui.epf)
        assertEquals(listOf(attachment), viewModel.ui.attachments)
    }

    @Test
    fun newEvent_hasNoEventId() {
        assertNull(viewModel.ui.eventId)
    }

    // ---------- submitting a draft or saving changes to a pending event ----------

    @Test
    fun submittingASavedEvent_savesChangesAsPendingNotCreate() {
        viewModel.loadEvent(savedEvent(EventStatus.DRAFT), listOf(poster), listOf(epf, attachment))

        viewModel.submit("club1")

        assertEquals(1, fakeSave.calls)
        assertEquals(0, createCalls)
        assertEquals("event1", fakeSave.eventId)
        assertEquals("club1", fakeSave.clubId)
        assertEquals(EventStatus.PENDING, fakeSave.status)
        assertEquals(listOf(poster), fakeSave.posters)
        assertEquals(listOf(epf, attachment), fakeSave.files)
    }

    @Test
    fun submittingASavedEventWithoutAnEpf_isNotSaved() {
        viewModel.loadEvent(savedEvent(EventStatus.DRAFT), emptyList(), emptyList())

        viewModel.submit("club1")

        assertEquals(0, fakeSave.calls)
        assertTrue(viewModel.ui.errors.containsKey(EventField.EPF))
    }

    @Test
    fun successfulSubmit_marksSubmitted() {
        viewModel.loadEvent(savedEvent(EventStatus.DRAFT), emptyList(), listOf(epf))
        viewModel.submit("club1")

        fakeSave.answer(true, "event1")

        assertTrue(viewModel.ui.submitted)
        assertFalse(viewModel.ui.isSubmitting)
    }

    @Test
    fun failedSubmit_keepsTheFormAndTheEventId() {
        viewModel.loadEvent(savedEvent(EventStatus.PENDING), emptyList(), listOf(epf))
        viewModel.submit("club1")

        fakeSave.answer(false, "This event is approved and can no longer be edited")

        assertFalse(viewModel.ui.submitted)
        assertEquals("event1", viewModel.ui.eventId)
        assertEquals("Jazz Night", viewModel.ui.form.title)
        assertEquals("This event is approved and can no longer be edited", viewModel.ui.message)
    }

    // ---------- saving a draft again ----------

    @Test
    fun savingASavedDraft_savesChangesAsDraftNotANewDraft() {
        viewModel.loadEvent(savedEvent(EventStatus.DRAFT), emptyList(), emptyList())
        viewModel.onFieldChange(EventField.TITLE, "Jazz Night 2")

        viewModel.saveDraft("club1")

        assertEquals(1, fakeSave.calls)
        assertEquals(0, draftCalls)
        assertEquals("event1", fakeSave.eventId)
        assertEquals(EventStatus.DRAFT, fakeSave.status)
    }

    // a draft does not need the EPF, so saving it again works without one
    @Test
    fun savingASavedDraftWithoutAnEpf_isAllowed() {
        viewModel.loadEvent(savedEvent(EventStatus.DRAFT), emptyList(), emptyList())

        viewModel.saveDraft("club1")

        assertEquals(1, fakeSave.calls)
    }

    @Test
    fun successfulDraftSave_marksDraftSaved() {
        viewModel.loadEvent(savedEvent(EventStatus.DRAFT), emptyList(), emptyList())
        viewModel.saveDraft("club1")

        fakeSave.answer(true, "event1")

        assertTrue(viewModel.ui.draftSaved)
    }
}
