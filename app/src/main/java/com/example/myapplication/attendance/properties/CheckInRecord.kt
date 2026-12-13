/*
 * What the phone signs for a scan, and the checks made on it.
 */
package com.example.myapplication.attendance.properties

import java.security.SecureRandom
import java.util.Random

/**
 * A random number that makes every record unique, so a copy of one already accepted is
 * recognised. It is not a secret and does not stop forgery, the signature does that.
 */
object Nonce {
    const val LENGTH = 8

    // Leading zeros are kept, so "00012345" is a normal nonce.
    fun generate(random: Random = SecureRandom()): String =
        buildString { repeat(LENGTH) { append(random.nextInt(10)) } }

    fun isWellFormed(nonce: String): Boolean =
        nonce.length == LENGTH && nonce.all { it in '0'..'9' }
}

/**
 * What the phone makes after a scan. Its key signs signedMessage, and
 * the server checks the signature over the same text.
 *
 * @property studentId Id of the user, empty while logged out.
 * @property eventId Id of the event.
 * @property purpose Sign in or sign out.
 * @property slot The slot of the scanned QR, not of the phone's clock.
 * @property code The code that was scanned or typed.
 * @property nonce The record's random number.
 */
data class CheckInRecord(
    val studentId: String,
    val eventId: String,
    val purpose: Purpose,
    val slot: Long,        // taken from the scanned QR, NOT from the phone's clock
    val code: String,      // taken from the scanned QR
    val nonce: String
) {
    fun canonicalMessage(): String {
        // "|" separates the fields, so it must not appear inside the ids.
        require(studentId.none { it == '|' } && eventId.none { it == '|' }) { "ids must not contain |" }
        return listOf("SCPD1", studentId, eventId, purpose.name, slot.toString(), code, nonce)
            .joinToString("|")
    }

    // What the phone actually signs: the record and when it was scanned, so a saved scan can not be edited.
    // scanElapsed is the time since the phone was switched on, which changing the clock does not affect.
    // The server builds the same text (functions/attendanceRules.js).
    fun signedMessage(scanWall: Long, scanElapsed: Long, bootCount: Int): String =
        canonicalMessage() + "|" + scanWall + "|" + scanElapsed + "|" + bootCount
}

/**
 * What the checks on a record found.
 */
enum class VerifyResult {
    OK,
    MALFORMED_NONCE,
    DUPLICATE_NONCE,
    WRONG_CODE,
    TOO_EARLY,
    EXPIRED
}

/**
 * The rules applied to a record after its signature has been checked.
 */
object CheckInVerifier {

    // usedNonces: the nonces already accepted for this student.
    // enforceFreshness: true for a record that arrives right after the scan (online).
    //   false for a record that waited offline. Its arrival time says nothing about when
    //   the scan happened, so only the code, the nonce and the event window (checked
    //   elsewhere) can be enforced.
    fun verify(
        record: CheckInRecord,
        secret: String,
        nowMillis: Long,
        usedNonces: Set<String>,
        enforceFreshness: Boolean = true,
        graceMillis: Long = AttendanceToken.BIOMETRIC_GRACE_MILLIS
    ): VerifyResult {
        if (!Nonce.isWellFormed(record.nonce)) return VerifyResult.MALFORMED_NONCE
        if (record.nonce in usedNonces) return VerifyResult.DUPLICATE_NONCE

        val codeOk = AttendanceToken.isValid(secret, record.eventId, record.purpose, record.slot, record.code)
        if (!codeOk) return VerifyResult.WRONG_CODE

        if (enforceFreshness) {
            if (nowMillis < AttendanceToken.slotStart(record.slot) - AttendanceToken.CLOCK_SKEW_MILLIS) {
                return VerifyResult.TOO_EARLY
            }
            if (nowMillis > AttendanceToken.submitDeadline(record.slot, graceMillis)) {
                return VerifyResult.EXPIRED
            }
        }
        return VerifyResult.OK
    }
}