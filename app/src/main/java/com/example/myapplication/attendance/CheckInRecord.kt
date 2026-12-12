package com.example.myapplication.attendance

import java.security.SecureRandom
import java.util.Random

// A random number that makes every attendance record unique, so a copy of a record
// that was already accepted can be recognised and rejected (a "replay").
//
// 8 digits = 100 million values. That is plenty to tell one student's few records apart.
// It is NOT a secret and it does not stop forgery: the signature does that.
object Nonce {
    const val LENGTH = 8

    // Leading zeros are kept, so "00012345" is a normal nonce.
    fun generate(random: Random = SecureRandom()): String =
        buildString { repeat(LENGTH) { append(random.nextInt(10)) } }

    fun isWellFormed(nonce: String): Boolean =
        nonce.length == LENGTH && nonce.all { it in '0'..'9' }
}

// What the student's phone creates after a scan and the biometric prompt.
// The Android Keystore key signs canonicalMessage(), the server checks the signature
// over exactly the same text.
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
}

enum class VerifyResult {
    OK,
    MALFORMED_NONCE,
    DUPLICATE_NONCE,
    WRONG_CODE,
    TOO_EARLY,
    EXPIRED
}

// The rules the server applies to a record AFTER it has checked the signature.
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