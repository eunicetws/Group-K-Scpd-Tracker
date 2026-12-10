package com.example.myapplication.events.ui_components

import com.example.myapplication.events.properties.EventField
import com.example.myapplication.ui.events.component.CreateEventCall
import com.example.myapplication.ui.events.component.CreateEventViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import kotlinx.coroutines.Dispatchers
import org.junit.Test
import kotlinx.coroutines.CompletableDeferred

class CreateDraftTest {

    // Remembers what the view model sent, so a test can check it and answer later
    private class FakeCall {
        var calls = 0
        var clubId: String? = null
        var title: String? = null
        var pending: CompletableDeferred<String>? = null

        val call: CreateEventCall = { club, event, _, _ ->
            calls++
            this.clubId = club
            this.title = event.title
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

    private val fakeCreate = FakeCall()
    private val fakeDraft = FakeCall()
    private val viewModel = CreateEventViewModel(fakeCreate.call)

    init {
        viewModel.dispatcher = Dispatchers.Unconfined
        viewModel.saveDraftCall = fakeDraft.call
    }

    // a draft with only a title is saved, nothing else is filled in
    @Test
    fun titleOnly_savesADraftNotAnEvent() {
        viewModel.onFieldChange(EventField.TITLE, "Jazz Night")

        viewModel.saveDraft("club1")

        assertEquals(1, fakeDraft.calls)
        assertEquals(0, fakeCreate.calls)
        assertEquals("club1", fakeDraft.clubId)
        assertEquals("Jazz Night", fakeDraft.title)
        assertTrue(viewModel.ui.isSubmitting)
    }

    @Test
    fun noTitle_doesNotSaveADraft() {
        viewModel.saveDraft("club1")

        assertEquals(0, fakeDraft.calls)
        assertTrue(viewModel.ui.errors.containsKey(EventField.TITLE))
        assertFalse(viewModel.ui.isSubmitting)
    }

    @Test
    fun textInANumberBox_doesNotSaveADraft() {
        viewModel.onFieldChange(EventField.TITLE, "Jazz Night")
        viewModel.onFieldChange(EventField.CAPACITY, "lots")

        viewModel.saveDraft("club1")

        assertEquals(0, fakeDraft.calls)
        assertTrue(viewModel.ui.errors.containsKey(EventField.CAPACITY))
    }

    // a draft does not need the EPF or any date
    @Test
    fun noEpfAndNoDate_stillSavesADraft() {
        viewModel.onFieldChange(EventField.TITLE, "Jazz Night")

        viewModel.saveDraft("club1")

        assertFalse(viewModel.ui.errors.containsKey(EventField.EPF))
        assertFalse(viewModel.ui.errors.containsKey(EventField.START))
        assertEquals(1, fakeDraft.calls)
    }

    @Test
    fun successfulSave_clearsTheFormAndMarksDraftSaved() {
        viewModel.onFieldChange(EventField.TITLE, "Jazz Night")
        viewModel.saveDraft("club1")

        fakeDraft.answer(true, "event1")

        assertTrue(viewModel.ui.draftSaved)
        assertFalse(viewModel.ui.submitted)
        assertFalse(viewModel.ui.isSubmitting)
        assertEquals("", viewModel.ui.form.title)
    }

    @Test
    fun failedSave_keepsTheFormAndShowsTheMessage() {
        viewModel.onFieldChange(EventField.TITLE, "Jazz Night")
        viewModel.saveDraft("club1")

        fakeDraft.answer(false, "No network")

        assertFalse(viewModel.ui.draftSaved)
        assertFalse(viewModel.ui.isSubmitting)
        assertEquals("Jazz Night", viewModel.ui.form.title)
        assertEquals("No network", viewModel.ui.message)
    }

    @Test
    fun failedSaveWithoutAMessage_usesADefault() {
        viewModel.onFieldChange(EventField.TITLE, "Jazz Night")
        viewModel.saveDraft("club1")

        fakeDraft.answer(false, null)

        assertEquals("Could not save the draft", viewModel.ui.message)
    }

    @Test
    fun secondTapWhileSaving_isIgnored() {
        viewModel.onFieldChange(EventField.TITLE, "Jazz Night")

        viewModel.saveDraft("club1")
        viewModel.saveDraft("club1")

        assertEquals(1, fakeDraft.calls)
    }
}
