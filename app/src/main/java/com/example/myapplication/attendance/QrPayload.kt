package com.example.myapplication.attendance

import kotlin.math.ceil

// What the QR actually contains: "SCPD1:<eventId>:<IN|OUT>:<slot>:<code>".
// The slot is included so an old photo of the QR can be told apart from a wrong code.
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

// Everything the projector screen needs to show at one moment.
data class ProjectorDisplay(
    val qrText: String,
    val backupCode: String,    // formatted, e.g. "ABCD-EFGH"
    val secondsLeft: Int       // 1..15, until the code changes
)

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