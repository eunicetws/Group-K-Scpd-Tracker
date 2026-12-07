package com.example.myapplication.attendance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceTokenTest {

    private val secret = "test-secret"
    private val event = "event1"

    @Test fun knownAnswers_matchAnIndependentImplementation() {
        // Values worked out separately in Python (HMAC-SHA256), so a server written in
        // another language can check that it produces the same codes.
        assertEquals("RFN2T85F", AttendanceToken.codeFor(secret, event, Purpose.IN, 100))
        assertEquals("GLGK82NH", AttendanceToken.codeFor(secret, event, Purpose.OUT, 100))
        assertEquals("RGM869R4", AttendanceToken.codeFor(secret, event, Purpose.IN, 101))
    }

    @Test fun alphabet_has32DistinctCharsWithoutLookAlikes() {
        assertEquals(32, AttendanceToken.ALPHABET.length)
        assertEquals(32, AttendanceToken.ALPHABET.toSet().size)
        for (c in "01OI") assertFalse(AttendanceToken.ALPHABET.contains(c))
    }

    @Test fun code_hasTheRightLengthAndOnlyAlphabetChars() {
        val code = AttendanceToken.codeFor(secret, event, Purpose.IN, 5)
        assertEquals(AttendanceToken.CODE_LENGTH, code.length)
        assertTrue(code.all { AttendanceToken.ALPHABET.contains(it) })
    }

    @Test fun sameInputs_giveTheSameCode() {
        assertEquals(
            AttendanceToken.codeFor(secret, event, Purpose.IN, 100),
            AttendanceToken.codeFor(secret, event, Purpose.IN, 100)
        )
    }

    @Test fun anyChangeOfInput_changesTheCode() {
        val base = AttendanceToken.codeFor(secret, event, Purpose.IN, 100)
        assertNotEquals(base, AttendanceToken.codeFor(secret, event, Purpose.IN, 101))      // next slot
        assertNotEquals(base, AttendanceToken.codeFor(secret, event, Purpose.OUT, 100))     // IN vs OUT
        assertNotEquals(base, AttendanceToken.codeFor(secret, "event2", Purpose.IN, 100))   // other event
        assertNotEquals(base, AttendanceToken.codeFor("other-secret", event, Purpose.IN, 100))
    }

    @Test fun blankSecret_isRefused() {
        try {
            AttendanceToken.codeFor("  ", event, Purpose.IN, 1)
            throw AssertionError("expected an exception")
        } catch (e: IllegalArgumentException) {
            // expected
        }
    }

    @Test fun slots_changeEvery15Seconds() {
        assertEquals(0L, AttendanceToken.slotAt(0))
        assertEquals(0L, AttendanceToken.slotAt(14_999))
        assertEquals(1L, AttendanceToken.slotAt(15_000))
        assertEquals(15_000L, AttendanceToken.millisUntilNextSlot(0))
        assertEquals(1L, AttendanceToken.millisUntilNextSlot(14_999))
    }

    @Test fun isValid_requiresTheExactSlot() {
        val code = AttendanceToken.codeFor(secret, event, Purpose.IN, 100)
        assertTrue(AttendanceToken.isValid(secret, event, Purpose.IN, 100, code))
        assertFalse(AttendanceToken.isValid(secret, event, Purpose.IN, 101, code))
        assertFalse(AttendanceToken.isValid(secret, event, Purpose.OUT, 100, code))
    }

    @Test fun isValidNow_acceptsCurrentAndPreviousSlotOnly() {
        val now = 100 * AttendanceToken.SLOT_MILLIS + 5_000   // inside slot 100
        fun code(slot: Long) = AttendanceToken.codeFor(secret, event, Purpose.IN, slot)

        assertTrue(AttendanceToken.isValidNow(secret, event, Purpose.IN, code(100), now))
        assertTrue(AttendanceToken.isValidNow(secret, event, Purpose.IN, code(99), now))    // grace period
        assertFalse(AttendanceToken.isValidNow(secret, event, Purpose.IN, code(98), now))   // too old
        assertFalse(AttendanceToken.isValidNow(secret, event, Purpose.IN, code(101), now))  // from the future
    }

    @Test fun typedCode_ignoresCaseSpacesAndHyphens() {
        val now = 100 * AttendanceToken.SLOT_MILLIS
        val code = AttendanceToken.codeFor(secret, event, Purpose.IN, 100)
        val typed = AttendanceToken.formatForDisplay(code).lowercase().replace("-", " - ")
        assertTrue(AttendanceToken.isValidNow(secret, event, Purpose.IN, typed, now))
    }

    @Test fun wrongOrEmptyCode_isRejected() {
        val now = 100 * AttendanceToken.SLOT_MILLIS
        assertFalse(AttendanceToken.isValidNow(secret, event, Purpose.IN, "", now))
        assertFalse(AttendanceToken.isValidNow(secret, event, Purpose.IN, "AAAAAAAA", now))
    }

    @Test fun formatForDisplay_groupsInFours() {
        assertEquals("RFN2-T85F", AttendanceToken.formatForDisplay("RFN2T85F"))
    }

    @Test fun generatedSecrets_are64HexCharsAndDiffer() {
        val a = AttendanceToken.generateSecret()
        val b = AttendanceToken.generateSecret()
        assertEquals(64, a.length)
        assertTrue(a.all { it in "0123456789abcdef" })
        assertNotEquals(a, b)
    }

    // QR payload and projector display

    @Test fun payload_roundTrips() {
        val payload = QrPayload("event1", Purpose.OUT, 12345, "RFN2T85F")
        assertEquals("SCPD1:event1:OUT:12345:RFN2T85F", payload.encode())
        assertEquals(payload, QrPayload.parse(payload.encode()))
    }

    @Test fun parse_rejectsAnythingThatIsNotOurQr() {
        assertNull(QrPayload.parse(""))
        assertNull(QrPayload.parse("https://example.com"))
        assertNull(QrPayload.parse("SCPD2:event1:IN:1:RFN2T85F"))     // wrong prefix
        assertNull(QrPayload.parse("SCPD1:event1:SIDEWAYS:1:RFN2T85F")) // bad purpose
        assertNull(QrPayload.parse("SCPD1:event1:IN:abc:RFN2T85F"))   // slot not a number
        assertNull(QrPayload.parse("SCPD1:event1:IN:1:SHORT"))         // code too short
        assertNull(QrPayload.parse("SCPD1::IN:1:RFN2T85F"))            // no event id
        assertNull(QrPayload.parse("SCPD1:event1:IN:1"))               // missing part
    }

    @Test fun projectorDisplay_scannedPayloadVerifies() {
        val now = 100 * AttendanceToken.SLOT_MILLIS + 3_000
        val display = ProjectorLogic.at(secret, event, Purpose.IN, now)
        val scanned = QrPayload.parse(display.qrText)!!

        assertEquals(100L, scanned.slot)
        assertTrue(AttendanceToken.isValid(secret, event, scanned.purpose, scanned.slot, scanned.code))
        // the typed backup code under the QR is the same code
        assertEquals(scanned.code, AttendanceToken.normalize(display.backupCode))
        assertEquals(12, display.secondsLeft)   // 15s slot, 3s used
    }

    @Test fun projectorDisplay_secondsLeftStaysBetween1And15() {
        for (offset in listOf(0L, 1L, 7_499L, 14_000L, 14_999L)) {
            val seconds = ProjectorLogic.at(secret, event, Purpose.IN, offset).secondsLeft
            assertTrue("offset $offset gave $seconds", seconds in 1..15)
        }
    }

    @Test fun projectorDisplay_codeChangesWhenTheSlotChanges() {
        val a = ProjectorLogic.at(secret, event, Purpose.IN, 14_999)
        val b = ProjectorLogic.at(secret, event, Purpose.IN, 15_000)
        assertNotEquals(a.qrText, b.qrText)
    }
}