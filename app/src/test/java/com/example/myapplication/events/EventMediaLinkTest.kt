package com.example.myapplication.events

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
    fun posterTooBigMessage_showsTheLimit() {
        assertTrue(EventMedia.POSTER_TOO_BIG.contains("600 KB"))
    }

    // the check is only for the start of the text
    @Test
    fun linkInTheMiddleOfText_isNotALink() {
        assertFalse(EventMedia.isLink("see https://example.com"))
    }
}
