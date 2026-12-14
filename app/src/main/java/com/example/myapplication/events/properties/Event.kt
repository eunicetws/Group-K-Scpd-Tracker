package com.example.myapplication.events.properties

import java.util.Date

/**
 * Represents the approval status of an event.
 *
 * DRAFT     - Created by the club but not submitted for approval.
 * PENDING   - Awaiting administrator review.
 * APPROVED  - Approved and visible to students.
 * REJECTED  - Rejected by an administrator.
 * CANCELLED - Cancelled after submission or approval.
 */
enum class EventStatus {
    DRAFT,
    PENDING,
    APPROVED,
    REJECTED,
    CANCELLED
}

/**
 * Represents a session within a multi-session event.
 *
 * @property startTime Session start time in milliseconds since epoch.
 * @property endTime Session end time in milliseconds since epoch.
 */
data class EventSession(
    val startTime: Long = 0L,
    val endTime: Long = 0L
)

/**
 * Represents a club event.
 *
 * @property id Unique event identifier.
 * @property clubId ID of the organizing club.
 * @property title Event title.
 * @property startTime Event start time.
 * @property endTime Event end time.
 * @property sessions Additional event sessions.
 * @property venue Event location.
 * @property pointsRequested Merit or activity points requested.
 * @property description Event description.
 * @property targetParticipants Expected number of participants.
 * @property minimumMinutes How long a student has to stay, between check in and check out, to earn the points.
 * Events saved before this field existed use the default.
 * @property capacity Maximum participant capacity.
 * @property bookedCount Current number of registrations.
 * @property views Number of event views.
 * @property category Event category.
 * @property activityType Type of activity.
 * @property status Current approval status.
 * @property rejectionReason Reason for rejection, if applicable.
 * @property reviewedByName Name of administrator who reviewed the event.
 * @property reviewedByEmail Email of administrator who reviewed the event.
 * @property createdAt Event creation date and time.
 */
data class Event(
    val id: String = "",
    val clubId: String = "",
    val title: String = "",

    // Time, Place
    val startTime: Long = 0L,
    val endTime: Long = 0L,
    val sessions: List<EventSession> = emptyList(),
    val venue: String = "",

    // Points
    val pointsRequested: Int = 0,

    // Description
    val description: String = "",

    // Sign ups
    val targetParticipants: Int = 0,
    val minimumMinutes: Int = EventRules.DEFAULT_MINIMUM_MINUTES,
    val capacity: Int = 0,
    val bookedCount: Int = 0,

    // How many times students opened the event
    val views: Int = 0,

    // Category and activity type
    val category: String = "",
    val activityType: String = "",

    // Approval
    val status: EventStatus = EventStatus.PENDING,
    val rejectionReason: String? = null,

    // The admin who approved or denied the event, saved by the admin when they decide
    val reviewedByName: String? = null,
    val reviewedByEmail: String? = null,

    // Posted
    val createdAt: Date? = null
)

/**
 * Decides the dates of an event. With sessions they are the earliest session start and the latest session end,
 * without any they are the saved start and end time. Every event is passed through this as it is loaded.
 *
 * @return The event with the start and end time to use.
 */
fun Event.withSessionDates(): Event {
    if (sessions.isEmpty()) {
        return this
    }
    return copy(startTime = sessions.minOf { it.startTime }, endTime = sessions.maxOf { it.endTime })
}
