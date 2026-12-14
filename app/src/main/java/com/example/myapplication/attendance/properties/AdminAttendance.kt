/*
 * What the admin sees about attendance: one event's records.
 * The values come from the cloud functions in functions/points.js. No Firebase or Android in this file, so it can
 * be unit tested.
 */
package com.example.myapplication.attendance.properties

/**
 * One student's attendance at an event.
 *
 * @property uid Id of the student.
 * @property name Their name.
 * @property studentId Their student ID.
 * @property checkIn When they checked in, in milliseconds, or null.
 * @property checkOut When they checked out, in milliseconds, or null.
 * @property points The s-CPD points they have for this event.
 * @property flags Warnings on their scans, for example SAVED_OFFLINE.
 * @property invalidReason Why an admin invalidated the record, or null.
 */
data class AttendanceRecord(
    val uid: String,
    val name: String,
    val studentId: String,
    val checkIn: Long?,
    val checkOut: Long?,
    val points: Int,
    val flags: List<String>,
    val invalidReason: String?
)

/**
 * Reads the server's replies and checks what the admin types.
 *
 * @property MAX_REASON_LENGTH The longest reason for invalidating a record, the same as functions/points.js.
 */
object AdminAttendanceRules {

    const val MAX_REASON_LENGTH = 300

    /**
     * Checks the reason for invalidating a record. The student sees it, so one is needed.
     *
     * @param reason What was typed.
     * @return The message to show, or null if it can be used.
     */
    fun reasonError(reason: String): String? {
        val trimmed = reason.trim()
        if (trimmed.isEmpty()) {
            return "Enter a reason, the student sees it"
        }
        if (trimmed.length > MAX_REASON_LENGTH) {
            return "Keep the reason under $MAX_REASON_LENGTH characters"
        }
        return null
    }

    /**
     * Reads the reply of getEventAttendance.
     *
     * @param data The reply.
     * @return The records, anything without a student id left out.
     */
    fun readRecords(data: Map<*, *>): List<AttendanceRecord> {
        return maps(data["records"]).mapNotNull { record ->
            val uid = record["uid"] as? String ?: return@mapNotNull null
            AttendanceRecord(
                uid = uid,
                name = text(record["name"]),
                studentId = text(record["studentId"]),
                checkIn = (record["checkIn"] as? Number)?.toLong(),
                checkOut = (record["checkOut"] as? Number)?.toLong(),
                points = (record["points"] as? Number)?.toInt() ?: 0,
                flags = (record["flags"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                invalidReason = record["invalidReason"] as? String
            )
        }
    }

    private fun maps(value: Any?): List<Map<*, *>> {
        return (value as? List<*>)?.filterIsInstance<Map<*, *>>() ?: emptyList()
    }

    private fun text(value: Any?): String {
        return value as? String ?: "-"
    }
}
