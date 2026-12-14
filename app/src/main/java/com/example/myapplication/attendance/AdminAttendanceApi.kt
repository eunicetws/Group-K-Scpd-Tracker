package com.example.myapplication.attendance

import com.example.myapplication.attendance.properties.AdminAttendanceRules
import com.example.myapplication.attendance.properties.AttendanceRecord
import com.google.firebase.functions.FirebaseFunctions
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.tasks.await

/**
 * The admin's attendance calls, to the cloud functions in functions/points.js. The server checks the user is an
 * admin, and each call throws with a message to show when it refuses.
 */
object AdminAttendanceApi {

    private suspend fun call(name: String, data: Map<String, Any?>): Map<*, *> {
        val reply = FirebaseFunctions.getInstance("us-central1")
            .getHttpsCallable(name)
            .withTimeout(30, TimeUnit.SECONDS)
            .call(data)
            .await()
        return reply.getData() as? Map<*, *> ?: throw Exception("The server gave no answer")
    }

    /**
     * Gets everyone who checked in to an event, with the points they were given.
     *
     * @param eventId Id of the event.
     * @return The records, sorted by name.
     * @throws Exception If they can not be loaded.
     */
    suspend fun getAttendance(eventId: String): List<AttendanceRecord> {
        return AdminAttendanceRules.readRecords(call("getEventAttendance", mapOf("eventId" to eventId)))
    }

    /**
     * Marks a student's attendance invalid. The server takes the points back with a reversing ledger entry.
     *
     * @param eventId Id of the event.
     * @param uid Id of the student.
     * @param reason Why, shown to the student.
     * @throws Exception If the server refuses or can not be reached.
     */
    suspend fun invalidate(eventId: String, uid: String, reason: String) {
        call("invalidateAttendance", mapOf("eventId" to eventId, "uid" to uid, "reason" to reason.trim()))
    }
}
