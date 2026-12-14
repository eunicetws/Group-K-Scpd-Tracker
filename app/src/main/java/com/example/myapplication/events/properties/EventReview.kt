package com.example.myapplication.events.properties

/**
 * The rules of the admin's decision to approve or reject an event. No Firebase in this file, so it can be unit
 * tested. Used by AdminEventManager and AdminApprovalViewModel.
 *
 * @property MAX_REASON_LENGTH The longest comment an admin can leave on an event, in characters.
 */
object EventReview {

    const val MAX_REASON_LENGTH = 300

    /**
     * Checks whether an event can still be approved or rejected. Only an event waiting for approval can, because
     * approved, rejected and cancelled events are final.
     *
     * @param status The event's status.
     * @return True if the event is pending.
     */
    fun canDecide(status: EventStatus): Boolean = status == EventStatus.PENDING

    /**
     * Checks the comment given when rejecting an event. The club sees it, so a rejection must always explain
     * what to fix.
     *
     * @param reason The comment the admin typed.
     * @return The error message to show, or null if the comment can be used. Spaces around it do not count
     * towards the length.
     */
    fun validateRejectionReason(reason: String): String? = when {
        reason.isBlank() -> "Enter a reason so the club knows what to fix"
        reason.trim().length > MAX_REASON_LENGTH -> "Keep the reason under $MAX_REASON_LENGTH characters"
        else -> null
    }
}
