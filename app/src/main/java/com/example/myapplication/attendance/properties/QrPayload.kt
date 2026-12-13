/*
 * The text inside the QR and what the committee screen shows.
 */
package com.example.myapplication.attendance.properties

import kotlin.math.ceil

/**
 * The text inside the QR.
 *
 * @property eventId Id of the event.
 * @property purpose Sign in or out.
 * @property slot The slot the code belongs to.
 * @property code The code of that slot.
 */
data class QrPayload(
    val eventId: String,
    val purpose: Purpose,
    val slot: Long,
    val code: String
) {
    fun encode(): String = "$PREFIX:$eventId:${purpose.name}:$slot:$code"

    companion object {
        const val PREFIX = "SCPD1"

        // Returns null for anything that is not one of our QR codes. The scanner must
        // reject those instead of crashing on random QR codes.
        fun parse(text: String): QrPayload? {
            val parts = text.trim().split(":")
            if (parts.size != 5 || parts[0] != PREFIX) return null
            val eventId = parts[1]
            val purpose = Purpose.entries.firstOrNull { it.name == parts[2] } ?: return null
            val slot = parts[3].toLongOrNull() ?: return null
            val code = parts[4]
            if (eventId.isEmpty() || code.length != AttendanceToken.CODE_LENGTH) return null
            return QrPayload(eventId, purpose, slot, code)
        }
    }
}

/**
 * What the committee screen shows at one moment.
 *
 * @property qrText The text inside the QR.
 * @property backupCode The code a student can type.
 * @property secondsLeft Seconds until the code changes.
 */
data class ProjectorDisplay(
    val qrText: String,
    val backupCode: String,    // formatted, e.g. "ABCD-EFGH"
    val secondsLeft: Int       // 1..7, until the code changes
)

/**
 * Works out what the committee screen shows, for the preview and demo.
 */
object ProjectorLogic {
    fun at(secret: String, eventId: String, purpose: Purpose, nowMillis: Long): ProjectorDisplay {
        val slot = AttendanceToken.slotAt(nowMillis)
        val code = AttendanceToken.codeFor(secret, eventId, purpose, slot)
        return ProjectorDisplay(
            qrText = QrPayload(eventId, purpose, slot, code).encode(),
            backupCode = AttendanceToken.formatForDisplay(code),
            secondsLeft = ceil(AttendanceToken.millisUntilNextSlot(nowMillis) / 1000.0).toInt()
        )
    }
}