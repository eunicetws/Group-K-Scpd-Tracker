package com.example.myapplication.events

import com.example.myapplication.events.properties.EventStatus

// Pure rules for the admin's approve / reject decision (no Firebase, easy to unit test).
object EventReview {

    const val MAX_REASON_LENGTH = 300

    // only an event that is still waiting can be approved or rejected.
    // Approved, rejected and cancelled events are final.
    fun canDecide(status: EventStatus): Boolean = status == EventStatus.PENDING

    // The club sees this text, so a rejection must always explain itself.
    // Returns an error message, or null if the reason is fine.
    fun validateRejectionReason(reason: String): String? = when {
        reason.isBlank() -> "Enter a reason so the club knows what to fix"
        reason.trim().length > MAX_REASON_LENGTH -> "Keep the reason under $MAX_REASON_LENGTH characters"
        else -> null
    }
}
