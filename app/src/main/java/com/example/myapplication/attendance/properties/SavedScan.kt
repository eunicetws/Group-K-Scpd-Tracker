/*
 * One signed scan, as it is sent and as it is kept on the phone.
 */
package com.example.myapplication.attendance.properties

import org.json.JSONObject

/**
 * One signed scan.
 *
 * @property record What was scanned.
 * @property scanWall The phone's clock at the scan.
 * @property scanElapsed Time since the phone was switched on at the scan.
 * @property bootCount How many times the phone had been switched on.
 * @property signature The signature of the phone's key.
 * @property offline True if it could not be sent at once.
 * @property problem Why the server refused it, or null while it is waiting to be sent.
 */
data class SavedScan(
    val record: CheckInRecord,
    val scanWall: Long,
    val scanElapsed: Long,
    val bootCount: Int,
    val signature: String,
    val offline: Boolean = false,
    val problem: String? = null
) {
    /** The fields submitAttendance takes. */
    fun toMap(): Map<String, Any> = mapOf(
        "eventId" to record.eventId,
        "purpose" to record.purpose.name,
        "slot" to record.slot,
        "code" to record.code,
        "nonce" to record.nonce,
        "scanWall" to scanWall,
        "scanElapsed" to scanElapsed,
        "bootCount" to bootCount,
        "signature" to signature,
        "offline" to offline
    )

    fun toJson(): JSONObject {
        val json = JSONObject(toMap())
        json.put("studentId", record.studentId)
        json.put("problem", problem ?: "")
        return json
    }

    companion object {
        fun fromJson(json: JSONObject) = SavedScan(
            record = CheckInRecord(
                studentId = json.getString("studentId"),
                eventId = json.getString("eventId"),
                purpose = Purpose.valueOf(json.getString("purpose")),
                slot = json.getLong("slot"),
                code = json.getString("code"),
                nonce = json.getString("nonce")
            ),
            scanWall = json.getLong("scanWall"),
            scanElapsed = json.getLong("scanElapsed"),
            bootCount = json.getInt("bootCount"),
            signature = json.getString("signature"),
            offline = json.getBoolean("offline"),
            problem = json.optString("problem").ifEmpty { null }
        )
    }
}
