package com.example.myapplication.attendance

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

enum class Purpose { IN, OUT }

// The rotating code shown in the club's QR.
//
// ALGORITHM (the server must implement exactly the same thing):
//   slot = floor(unixTimeMillis / 15000)
//   hash = HMAC-SHA256(key = secret as UTF-8, message = "<eventId>|<IN or OUT>|<slot>")
//   code = for the first 8 bytes of hash: ALPHABET[byte % 32]

object AttendanceToken {

    const val SLOT_MILLIS = 15_000L
    const val CODE_LENGTH = 8

    // 32 characters, with the look-alikes 0, O, 1 and I removed so a code is easy to type.
    const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private const val HMAC = "HmacSHA256"

    fun slotAt(timeMillis: Long): Long = timeMillis / SLOT_MILLIS

    // 1..15000, never 0.
    fun millisUntilNextSlot(timeMillis: Long): Long = SLOT_MILLIS - (timeMillis % SLOT_MILLIS)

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

    // The code is right for exactly this slot. Used when a record is checked later,
    // using the slot that was stored inside the QR.
    fun isValid(secret: String, eventId: String, purpose: Purpose, slot: Long, code: String): Boolean {
        val expected = codeFor(secret, eventId, purpose, slot).toByteArray(Charsets.UTF_8)
        val given = normalize(code).toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(expected, given)   // constant-time comparison
    }

    // The code is right for "now". The current slot and the previous one are accepted
    // (the grace period), nothing older and nothing from the future.
    fun isValidNow(secret: String, eventId: String, purpose: Purpose, code: String, nowMillis: Long): Boolean {
        val slot = slotAt(nowMillis)
        return isValid(secret, eventId, purpose, slot, code) ||
                isValid(secret, eventId, purpose, slot - 1, code)
    }
}