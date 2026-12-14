package com.example.myapplication.attendance.properties

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AdminAttendanceRulesTest {

    @Test
    fun reason_isRequiredAndLimited() {
        assertEquals("Enter a reason, the student sees it", AdminAttendanceRules.reasonError("  "))
        assertNull(AdminAttendanceRules.reasonError("Left early"))
        assertEquals(
            "Keep the reason under 300 characters",
            AdminAttendanceRules.reasonError("a".repeat(301))
        )
    }

    @Test
    fun readRecords_readsTheServerReply() {
        val reply = mapOf(
            "records" to listOf(
                mapOf(
                    "uid" to "u1", "name" to "Jane", "studentId" to "20512345", "checkIn" to 1000,
                    "checkOut" to null, "points" to 5, "flags" to listOf("SAVED_OFFLINE"), "invalidReason" to null
                ),
                mapOf("name" to "no id")
            )
        )

        val record = AdminAttendanceRules.readRecords(reply).single()

        assertEquals("Jane", record.name)
        assertEquals(1000L, record.checkIn)
        assertNull(record.checkOut)
        assertEquals(5, record.points)
        assertEquals(listOf("SAVED_OFFLINE"), record.flags)
    }
}
