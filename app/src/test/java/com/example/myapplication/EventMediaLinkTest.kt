package com.example.myapplication

import com.example.myapplication.events.EventMedia
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventMediaLinkTest {

    @Test
    fun httpsAddress_isALink() {
        assertTrue(EventMedia.isLink("https://example.com/poster.png"))
    }

    @Test
    fun httpAddress_isALink() {
        assertTrue(EventMedia.isLink("http://example.com/poster.png"))
    }

    // pasted links often have a space at the front or back
    @Test
    fun linkWithSpacesAround_isALink() {
        assertTrue(EventMedia.isLink("  https://example.com/poster.png  "))
    }

    // a poster saved in Firestore is base64 text, not a link
    @Test
    fun base64Text_isNotALink() {
        assertFalse(EventMedia.isLink("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJ"))
    }

    @Test
    fun blankText_isNotALink() {
        assertFalse(EventMedia.isLink(""))
        assertFalse(EventMedia.isLink("   "))
    }

    @Test
    fun otherWebSchemes_areNotLinks() {
        assertFalse(EventMedia.isLink("ftp://example.com/poster.png"))
        assertFalse(EventMedia.isLink("www.example.com/poster.png"))
    }

    // ---------- poster size limit ----------

    @Test
    fun fileAtTheLimit_isNotTooLarge() {
        assertFalse(EventMedia.isPosterSourceTooLarge(EventMedia.MAXIMUM_POSTER_SOURCE_BYTES))
    }

    @Test
    fun fileOverTheLimit_isTooLarge() {
        assertTrue(EventMedia.isPosterSourceTooLarge(EventMedia.MAXIMUM_POSTER_SOURCE_BYTES + 1))
    }

    @Test
    fun smallFile_isNotTooLarge() {
        assertFalse(EventMedia.isPosterSourceTooLarge(200 * 1024L))
    }

    // some phones do not say the size of a file, it is checked again after it is shrunk
    @Test
    fun unknownSize_isNotTooLarge() {
        assertFalse(EventMedia.isPosterSourceTooLarge(-1L))
    }

    @Test
    fun tooLargeMessage_showsTheLimit() {
        assertTrue(EventMedia.posterTooLargeMessage().contains("300 MB"))
    }

    @Test
    fun stillTooBigMessage_showsTheLimit() {
        assertTrue(EventMedia.posterStillTooBigMessage().contains("600 KB"))
    }

    // the check is only for the start of the text
    @Test
    fun linkInTheMiddleOfText_isNotALink() {
        assertFalse(EventMedia.isLink("see https://example.com"))
    }
}
