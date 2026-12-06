package com.example.myapplication.events

import java.util.Date

// DRAFT is saved by the club but not yet sent for approval, REJECTED is shown as Denied
enum class EventStatus { DRAFT, PENDING, APPROVED, REJECTED, CANCELLED }

data class EventSession(
    val startTime: Long = 0L,
    val endTime: Long = 0L
)

data class Event(
    val id: String = "",
    val clubId: String = "",
    val title: String = "",

    // Time, Place
    val startTime: Long = 0L,
    val endTime: Long = 0L,
    val sessions: List<EventSession> = emptyList(),
    val venue: String = "",

    // Prices and points
    val memberPrice: Double = 0.0,
    val nonMemberPrice: Double = 0.0,
    val pointsRequested: Int = 0,

    // Description
    val description: String = "",

    // Sign ups
    val targetParticipants: Int = 0,
    val capacity: Int = 0,
    val bookedCount: Int = 0,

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
