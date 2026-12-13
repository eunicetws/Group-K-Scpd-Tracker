/*
 * The rotating codes of the QR, and the timing rules around them.
 */
package com.example.myapplication.attendance.properties

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Whether a scan signs in or out.
 */
enum class Purpose { IN, OUT }

/**
 * The rotating code shown in the club's QR. The server does the same in functions/attendanceRules.js.
 * 
 * slot = the time in milliseconds divided by 7000. code = the first 8 bytes of
 * HMAC-SHA256(secret, "eventId|IN or OUT|slot"), each picking a character of ALPHABET.
 */
object AttendanceToken {

    const val SLOT_MILLIS = 7_000L

    // Time left to finish the biometric prompt and send the record after the QR's slot ended.
    const val BIOMETRIC_GRACE_MILLIS = 8_000L

    // Typing 8 characters takes longer than a scan, so the typed backup code gets more time.
    const val TYPED_GRACE_MILLIS = 20_000L

    // Allowed difference between the club phone's clock and the server's clock.
    const val CLOCK_SKEW_MILLIS = 2_000L

    const val CODE_LENGTH = 8

    // A typed code is the first 6 characters of the QR's code, the same as functions/attendanceRules.js
    const val TYPED_LENGTH = 6

    // 32 characters, with the look-alikes 0, O, 1 and I removed so a code is easy to type.
    const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private const val HMAC = "HmacSHA256"

    fun slotAt(timeMillis: Long): Long = timeMillis / SLOT_MILLIS

    fun slotStart(slot: Long): Long = slot * SLOT_MILLIS

    fun slotEnd(slot: Long): Long = (slot + 1) * SLOT_MILLIS

    // 1..7000, never 0.
    fun millisUntilNextSlot(timeMillis: Long): Long = SLOT_MILLIS - (timeMillis % SLOT_MILLIS)

    // The last moment a record for this slot is accepted (QR end + grace period).
    fun submitDeadline(slot: Long, graceMillis: Long = BIOMETRIC_GRACE_MILLIS): Long =
        slotEnd(slot) + graceMillis

    // Is "now" inside the allowed time for a record made from this slot's QR?
    fun isFresh(slot: Long, nowMillis: Long, graceMillis: Long = BIOMETRIC_GRACE_MILLIS): Boolean =
        nowMillis >= slotStart(slot) - CLOCK_SKEW_MILLIS &&
                nowMillis <= submitDeadline(slot, graceMillis)

    // The per-event secret. 32 random bytes as 64 hex characters (hex avoids Base64,
    // which needs a newer Android version than minSdk 24).
    fun generateSecret(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun codeFor(secret: String, eventId: String, purpose: Purpose, slot: Long): String {
        require(secret.isNotBlank()) { "secret must not be blank" }
        val mac = Mac.getInstance(HMAC)
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), HMAC))
        val hash = mac.doFinal("$eventId|${purpose.name}|$slot".toByteArray(Charsets.UTF_8))
        return buildString {
            for (i in 0 until CODE_LENGTH) {
                append(ALPHABET[(hash[i].toInt() and 0xFF) % ALPHABET.length])
            }
        }
    }

    // Lets people type "abcd-efgh" or "ABCD EFGH" and still match.
    fun normalize(input: String): String =
        input.filterNot { it == '-' || it.isWhitespace() }.uppercase()

    // "ABCDEFGH" -> "ABCD-EFGH", easier to read off a projector.
    fun formatForDisplay(code: String): String = code.chunked(4).joinToString("-")

    // The code is right for exactly this slot (says nothing about timing).
    fun isValid(secret: String, eventId: String, purpose: Purpose, slot: Long, code: String): Boolean {
        val expected = codeFor(secret, eventId, purpose, slot).toByteArray(Charsets.UTF_8)
        val given = normalize(code).toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(expected, given)   // constant-time comparison
    }

    // For a TYPED code, which carries no slot number: finds the slot it belongs to, or null.
    // Only slots whose time window (including grace) still includes "now" are tried.
    fun findSlotForTypedCode(
        secret: String,
        eventId: String,
        purpose: Purpose,
        code: String,
        nowMillis: Long,
        graceMillis: Long = TYPED_GRACE_MILLIS
    ): Long? {
        val oldest = slotAt(nowMillis - graceMillis - SLOT_MILLIS)
        val newest = slotAt(nowMillis + CLOCK_SKEW_MILLIS)
        for (slot in oldest..newest) {
            if (isFresh(slot, nowMillis, graceMillis) && isValid(secret, eventId, purpose, slot, code)) {
                return slot
            }
        }
        return null
    }

    fun isValidNow(
        secret: String,
        eventId: String,
        purpose: Purpose,
        code: String,
        nowMillis: Long,
        graceMillis: Long = TYPED_GRACE_MILLIS
    ): Boolean = findSlotForTypedCode(secret, eventId, purpose, code, nowMillis, graceMillis) != null
}