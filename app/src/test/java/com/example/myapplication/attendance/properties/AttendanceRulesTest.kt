package com.example.myapplication.attendance.properties

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AttendanceRulesTest {

    private val hour = 60 * 60 * 1000L
    private val start = 100 * hour
    private val end = 103 * hour

    // phase

    @Test
    fun moreThanAnHourBefore_hasNotStarted() {
        assertEquals(AttendancePhase.NOT_STARTED, AttendanceRules.phase(start - hour - 1, start, end))
    }

    @Test
    fun fromAnHourBeforeToADayAfter_isOpen() {
        assertEquals(AttendancePhase.OPEN, AttendanceRules.phase(start - hour, start, end))
        assertEquals(AttendancePhase.OPEN, AttendanceRules.phase(end + 24 * hour, start, end))
    }

    @Test
    fun moreThanADayAfter_hasEnded() {
        assertEquals(AttendancePhase.ENDED, AttendanceRules.phase(end + 24 * hour + 1, start, end))
    }

    @Test
    fun captions_sayWhyTheQrIsNotShown() {
        assertEquals("Event has not started", AttendanceRules.caption(AttendancePhase.NOT_STARTED))
        assertEquals("Event has ended", AttendanceRules.caption(AttendancePhase.ENDED))
        assertEquals("", AttendanceRules.caption(AttendancePhase.OPEN))
    }

    // CodeBatch

    private val batch = CodeBatch(startSlot = 100, checkIn = "AAAAAAAABBBBBBBB", checkOut = "CCCCCCCCDDDDDDDD")

    @Test
    fun codeFor_picksTheSlotAndPurpose() {
        assertEquals("AAAAAAAA", batch.codeFor(Purpose.IN, 100))
        assertEquals("DDDDDDDD", batch.codeFor(Purpose.OUT, 101))
        assertEquals(102L, batch.endSlot)
    }

    @Test
    fun codeFor_slotOutsideTheBatch_isNull() {
        assertNull(batch.codeFor(Purpose.IN, 99))
        assertNull(batch.codeFor(Purpose.IN, 102))
    }

    // signedMessage

    @Test
    fun signedMessage_matchesWhatTheServerChecks() {
        val record = CheckInRecord("student1", "event1", Purpose.IN, 100, "RFN2T85F", "12345678")

        assertEquals("SCPD1|student1|event1|IN|100|RFN2T85F|12345678|700500|5000|3", record.signedMessage(700500, 5000, 3))
    }
}
