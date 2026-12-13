package com.example.myapplication.attendance.properties

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceTokenTest {

    private val secret = "test-secret"
    private val event = "event1"

    // Slot 100 runs from 700,000 ms to 707,000 ms (7-second slots).
    private val slot = 100L
    private val start = AttendanceToken.slotStart(slot)      // 700_000
    private val end = AttendanceToken.slotEnd(slot)          // 707_000

    // ---------- the code itself ----------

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

    @Test fun anyChangeOfInput_changesTheCode() {
        val base = AttendanceToken.codeFor(secret, event, Purpose.IN, 100)
        assertEquals(base, AttendanceToken.codeFor(secret, event, Purpose.IN, 100))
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

    @Test fun generatedSecrets_are64HexCharsAndDiffer() {
        val a = AttendanceToken.generateSecret()
        val b = AttendanceToken.generateSecret()
        assertEquals(64, a.length)
        assertTrue(a.all { it in "0123456789abcdef" })
        assertNotEquals(a, b)
    }

    // ---------- the 7-second slots ----------

    @Test fun slots_lastSevenSeconds() {
        assertEquals(7_000L, AttendanceToken.SLOT_MILLIS)
        assertEquals(0L, AttendanceToken.slotAt(0))
        assertEquals(0L, AttendanceToken.slotAt(6_999))
        assertEquals(1L, AttendanceToken.slotAt(7_000))
        assertEquals(7_000L, AttendanceToken.millisUntilNextSlot(0))
        assertEquals(1L, AttendanceToken.millisUntilNextSlot(6_999))
        assertEquals(700_000L, start)
        assertEquals(707_000L, end)
    }

    @Test fun isValid_requiresTheExactSlot() {
        val code = AttendanceToken.codeFor(secret, event, Purpose.IN, 100)
        assertTrue(AttendanceToken.isValid(secret, event, Purpose.IN, 100, code))
        assertFalse(AttendanceToken.isValid(secret, event, Purpose.IN, 101, code))
        assertFalse(AttendanceToken.isValid(secret, event, Purpose.OUT, 100, code))
    }

    // ---------- the grace period ----------

    @Test fun isFresh_coversTheSlotPlusTheBiometricGrace() {
        assertTrue(AttendanceToken.isFresh(slot, start))                                  // QR just appeared
        assertTrue(AttendanceToken.isFresh(slot, end))                                    // QR just ended
        assertTrue(AttendanceToken.isFresh(slot, end + AttendanceToken.BIOMETRIC_GRACE_MILLIS))      // last moment
        assertFalse(AttendanceToken.isFresh(slot, end + AttendanceToken.BIOMETRIC_GRACE_MILLIS + 1)) // too late
    }

    @Test fun isFresh_allowsASmallClockDifferenceButNoMore() {
        assertTrue(AttendanceToken.isFresh(slot, start - AttendanceToken.CLOCK_SKEW_MILLIS))
        assertFalse(AttendanceToken.isFresh(slot, start - AttendanceToken.CLOCK_SKEW_MILLIS - 1))
    }

    @Test fun biometricPrompt_mayFinishAfterTheQrHasChanged() {
        // Student scans in the very last second of the slot, then takes 7 seconds
        // for the biometric prompt. The QR on the projector has already changed.
        val submittedAt = end - 1_000 + 7_000
        assertTrue(submittedAt > end)
        assertTrue(AttendanceToken.isFresh(slot, submittedAt))
    }

    @Test fun submitDeadline_isSlotEndPlusGrace() {
        assertEquals(end + 8_000, AttendanceToken.submitDeadline(slot))
        assertEquals(end + 20_000, AttendanceToken.submitDeadline(slot, AttendanceToken.TYPED_GRACE_MILLIS))
    }

    // ---------- typed backup code (no slot number, so it is searched for) ----------

    @Test fun typedCode_foundWhileInsideItsWindow() {
        val code = AttendanceToken.codeFor(secret, event, Purpose.IN, slot)
        assertEquals(slot, AttendanceToken.findSlotForTypedCode(secret, event, Purpose.IN, code, start + 3_000))
        // still accepted late in the typed grace period
        val late = end + AttendanceToken.TYPED_GRACE_MILLIS
        assertEquals(slot, AttendanceToken.findSlotForTypedCode(secret, event, Purpose.IN, code, late))
    }

    @Test fun typedCode_rejectedWhenTooOld() {
        val code = AttendanceToken.codeFor(secret, event, Purpose.IN, slot)
        val tooLate = end + AttendanceToken.TYPED_GRACE_MILLIS + 1
        assertNull(AttendanceToken.findSlotForTypedCode(secret, event, Purpose.IN, code, tooLate))
    }

    @Test fun typedCode_fromTheFutureIsRejected() {
        val nextCode = AttendanceToken.codeFor(secret, event, Purpose.IN, slot + 1)
        // now is early in slot 100, the code of slot 101 should not exist yet
        assertNull(AttendanceToken.findSlotForTypedCode(secret, event, Purpose.IN, nextCode, start + 1_000))
    }

    @Test fun typedCode_wrongPurposeOrEmptyOrWrongIsRejected() {
        val code = AttendanceToken.codeFor(secret, event, Purpose.IN, slot)
        val now = start + 1_000
        assertFalse(AttendanceToken.isValidNow(secret, event, Purpose.OUT, code, now))
        assertFalse(AttendanceToken.isValidNow(secret, event, Purpose.IN, "", now))
        assertFalse(AttendanceToken.isValidNow(secret, event, Purpose.IN, "AAAAAAAA", now))
    }

    @Test fun typedCode_ignoresCaseSpacesAndHyphens() {
        val code = AttendanceToken.codeFor(secret, event, Purpose.IN, slot)
        val typed = AttendanceToken.formatForDisplay(code).lowercase().replace("-", " - ")
        assertTrue(AttendanceToken.isValidNow(secret, event, Purpose.IN, typed, start + 1_000))
    }

    @Test fun formatForDisplay_groupsInFours() {
        assertEquals("RFN2-T85F", AttendanceToken.formatForDisplay("RFN2T85F"))
    }

    // ---------- QR payload and projector display ----------

    @Test fun payload_roundTrips() {
        val payload = QrPayload("event1", Purpose.OUT, 12345, "RFN2T85F")
        assertEquals("SCPD1:event1:OUT:12345:RFN2T85F", payload.encode())
        assertEquals(payload, QrPayload.parse(payload.encode()))
    }

    @Test fun parse_rejectsAnythingThatIsNotOurQr() {
        assertNull(QrPayload.parse(""))
        assertNull(QrPayload.parse("https://example.com"))
        assertNull(QrPayload.parse("SCPD2:event1:IN:1:RFN2T85F"))       // wrong prefix
        assertNull(QrPayload.parse("SCPD1:event1:SIDEWAYS:1:RFN2T85F")) // bad purpose
        assertNull(QrPayload.parse("SCPD1:event1:IN:abc:RFN2T85F"))     // slot not a number
        assertNull(QrPayload.parse("SCPD1:event1:IN:1:SHORT"))          // code too short
        assertNull(QrPayload.parse("SCPD1::IN:1:RFN2T85F"))             // no event id
        assertNull(QrPayload.parse("SCPD1:event1:IN:1"))                // missing part
    }

    @Test fun projectorDisplay_scannedPayloadVerifies() {
        val now = start + 3_000
        val display = ProjectorLogic.at(secret, event, Purpose.IN, now)
        val scanned = QrPayload.parse(display.qrText)!!

        assertEquals(100L, scanned.slot)
        assertTrue(AttendanceToken.isValid(secret, event, scanned.purpose, scanned.slot, scanned.code))
        assertEquals(scanned.code, AttendanceToken.normalize(display.backupCode))
        assertEquals(4, display.secondsLeft)   // 7s slot, 3s used
    }

    @Test fun projectorDisplay_secondsLeftStaysBetween1And7() {
        for (offset in listOf(0L, 1L, 3_499L, 6_000L, 6_999L)) {
            val seconds = ProjectorLogic.at(secret, event, Purpose.IN, offset).secondsLeft
            assertTrue("offset $offset gave $seconds", seconds in 1..7)
        }
    }

    @Test fun projectorDisplay_codeChangesWhenTheSlotChanges() {
        val a = ProjectorLogic.at(secret, event, Purpose.IN, 6_999)
        val b = ProjectorLogic.at(secret, event, Purpose.IN, 7_000)
        assertNotEquals(a.qrText, b.qrText)
    }

    // ---------- the nonce ----------

    @Test fun nonce_hasEightDigits() {
        assertEquals(8, Nonce.LENGTH)
        repeat(200) { assertTrue(Nonce.isWellFormed(Nonce.generate())) }
    }

    @Test fun nonce_keepsLeadingZeros() {
        // A fake random source that always answers 0.
        val zeros = object : Random() { override fun nextInt(bound: Int) = 0 }
        assertEquals("00000000", Nonce.generate(zeros))
    }

    @Test fun nonce_successiveValuesDiffer() {
        val random = Random(42)
        assertNotEquals(Nonce.generate(random), Nonce.generate(random))
    }

    @Test fun nonce_formatCheck() {
        assertTrue(Nonce.isWellFormed("12345678"))
        assertTrue(Nonce.isWellFormed("00000001"))
        assertFalse(Nonce.isWellFormed("1234567"))     // 7 digits
        assertFalse(Nonce.isWellFormed("123456789"))   // 9 digits
        assertFalse(Nonce.isWellFormed("1234567a"))
        assertFalse(Nonce.isWellFormed("1234 678"))
        assertFalse(Nonce.isWellFormed(""))
    }

    // ---------- the record and the server-side rules ----------

    private fun record(
        purpose: Purpose = Purpose.IN,
        slot: Long = this.slot,
        nonce: String = "12345678",
        code: String = AttendanceToken.codeFor(secret, event, purpose, slot)
    ) = CheckInRecord("student1", event, purpose, slot, code, nonce)

    private fun verify(
        record: CheckInRecord,
        now: Long,
        used: Set<String> = emptySet(),
        enforceFreshness: Boolean = true
    ) = CheckInVerifier.verify(record, secret, now, used, enforceFreshness)

    @Test fun canonicalMessage_isFixedAndChangesWithAnyField() {
        val r = record()
        assertEquals("SCPD1|student1|event1|IN|100|RFN2T85F|12345678", r.canonicalMessage())
        assertNotEquals(r.canonicalMessage(), r.copy(nonce = "12345679").canonicalMessage())
        assertNotEquals(r.canonicalMessage(), r.copy(slot = 101).canonicalMessage())
        assertNotEquals(r.canonicalMessage(), r.copy(studentId = "student2").canonicalMessage())
    }

    @Test fun canonicalMessage_refusesIdsContainingTheSeparator() {
        try {
            record().copy(studentId = "a|b").canonicalMessage()
            throw AssertionError("expected an exception")
        } catch (e: IllegalArgumentException) {
            // expected
        }
    }

    @Test fun verify_acceptsARecordSentWhileTheQrIsShowing() {
        assertEquals(VerifyResult.OK, verify(record(), start + 2_000))
    }

    @Test fun verify_acceptsARecordSentDuringTheGracePeriod() {
        assertEquals(VerifyResult.OK, verify(record(), end + 7_000))
        assertEquals(VerifyResult.OK, verify(record(), end + AttendanceToken.BIOMETRIC_GRACE_MILLIS))
    }

    @Test fun verify_rejectsARecordAfterTheGracePeriod() {
        assertEquals(VerifyResult.EXPIRED, verify(record(), end + AttendanceToken.BIOMETRIC_GRACE_MILLIS + 1))
    }

    @Test fun verify_rejectsAForwardedOldQr() {
        // A friend forwards a photo of the QR and the absent student submits a minute later.
        assertEquals(VerifyResult.EXPIRED, verify(record(), end + 60_000))
    }

    @Test fun verify_rejectsARecordFromTheFuture() {
        assertEquals(VerifyResult.TOO_EARLY, verify(record(), start - 10_000))
    }

    @Test fun verify_rejectsAWrongCode() {
        assertEquals(VerifyResult.WRONG_CODE, verify(record(code = "AAAAAAAA"), start + 1_000))
    }

    @Test fun verify_rejectsACheckInCodeUsedForCheckOut() {
        val inCode = AttendanceToken.codeFor(secret, event, Purpose.IN, slot)
        assertEquals(VerifyResult.WRONG_CODE, verify(record(purpose = Purpose.OUT, code = inCode), start + 1_000))
    }

    @Test fun verify_rejectsABadNonce() {
        assertEquals(VerifyResult.MALFORMED_NONCE, verify(record(nonce = "123"), start + 1_000))
    }

    @Test fun verify_rejectsAReusedNonce() {
        val r = record(nonce = "55555555")
        assertEquals(VerifyResult.OK, verify(r, start + 1_000))
        assertEquals(VerifyResult.DUPLICATE_NONCE, verify(r, start + 1_000, used = setOf("55555555")))
    }

    @Test fun verify_offlineRecordSkipsOnlyTheTimeCheck() {
        val hoursLater = end + 3 * 60 * 60 * 1000L
        // arrives late and would normally be EXPIRED...
        assertEquals(VerifyResult.EXPIRED, verify(record(), hoursLater))
        // but an offline record is judged on its code and nonce only
        assertEquals(VerifyResult.OK, verify(record(), hoursLater, enforceFreshness = false))
        assertEquals(VerifyResult.WRONG_CODE, verify(record(code = "AAAAAAAA"), hoursLater, enforceFreshness = false))
        assertEquals(
            VerifyResult.DUPLICATE_NONCE,
            verify(record(), hoursLater, used = setOf("12345678"), enforceFreshness = false)
        )
    }
}