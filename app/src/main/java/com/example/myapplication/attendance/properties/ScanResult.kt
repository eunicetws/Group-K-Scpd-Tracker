/*
 * What the attendance cloud functions answer.
 */
package com.example.myapplication.attendance.properties



/**
 * What the server said about one scan.
 *
 * @property nonce The scan's number.
 * @property accepted True if it was recorded.
 * @property message What to show.
 * @property duplicate True if the event was already signed in or out.
 */
data class ScanResult(val nonce: String, val accepted: Boolean, val message: String, val duplicate: Boolean = false)

/**
 * The event a typed code belongs to.
 *
 * @property eventId Id of the event.
 * @property title The event's title.
 * @property purpose Whether the code checks in or out.
 * @property slot The slot the code was shown in.
 */
data class TypedMatch(val eventId: String, val title: String, val purpose: Purpose, val slot: Long)
