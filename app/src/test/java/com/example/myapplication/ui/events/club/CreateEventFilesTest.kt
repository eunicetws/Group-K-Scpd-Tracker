package com.example.myapplication.ui.events.club

import com.example.myapplication.events.properties.FileKind
import com.example.myapplication.events.properties.FileUpload
import com.example.myapplication.events.properties.PosterUpload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

// The posters, attachments and message of the create event form
class CreateEventFilesTest {

    private val viewModel = CreateEventViewModel { _, _, _, _ -> "event1" }

    private val map = FileUpload(FileKind.ATTACHMENT, "map.pdf", "application/pdf", "data1")
    private val plan = FileUpload(FileKind.ATTACHMENT, "plan.pdf", "application/pdf", "data2")

    // message

    @Test
    fun showMessage_showsTheMessageOnTheForm() {
        viewModel.showMessage("That file is too big")

        assertEquals("That file is too big", viewModel.ui.message)
        assertFalse(viewModel.ui.submitted)
    }

    // attachments

    @Test
    fun addAttachment_keepsThemInOrderAndClearsTheMessage() {
        viewModel.showMessage("Old message")

        viewModel.addAttachment(map)
        viewModel.addAttachment(plan)

        assertEquals(listOf(map, plan), viewModel.ui.attachments)
        assertEquals(null, viewModel.ui.message)
    }

    @Test
    fun removeAttachment_removesOnlyThatOne() {
        viewModel.addAttachment(map)
        viewModel.addAttachment(plan)

        viewModel.removeAttachment(0)

        assertEquals(listOf(plan), viewModel.ui.attachments)
    }

    @Test
    fun removeAttachment_positionOutsideTheList_changesNothing() {
        viewModel.addAttachment(map)

        viewModel.removeAttachment(-1)
        viewModel.removeAttachment(1)

        assertEquals(listOf(map), viewModel.ui.attachments)
    }

    // posters

    @Test
    fun removePoster_removesOnlyThatOne() {
        viewModel.addPoster(PosterUpload("first"))
        viewModel.addPoster(PosterUpload("second"))

        viewModel.removePoster(0)

        assertEquals(listOf(PosterUpload("second")), viewModel.ui.posters)
    }

    @Test
    fun removePoster_positionOutsideTheList_changesNothing() {
        viewModel.addPoster(PosterUpload("first"))

        viewModel.removePoster(-1)
        viewModel.removePoster(5)

        assertEquals(listOf(PosterUpload("first")), viewModel.ui.posters)
    }

    @Test
    fun setPosterAlternativeText_changesOnlyThatPoster() {
        viewModel.addPoster(PosterUpload("first"))
        viewModel.addPoster(PosterUpload("second"))

        viewModel.setPosterAlternativeText(1, "A crowd at the concert")

        assertEquals("", viewModel.ui.posters[0].alternativeText)
        assertEquals("A crowd at the concert", viewModel.ui.posters[1].alternativeText)
    }

    @Test
    fun setPosterAlternativeText_positionOutsideTheList_changesNothing() {
        viewModel.addPoster(PosterUpload("first"))

        viewModel.setPosterAlternativeText(3, "Nothing here")

        assertEquals(listOf(PosterUpload("first")), viewModel.ui.posters)
    }
}
