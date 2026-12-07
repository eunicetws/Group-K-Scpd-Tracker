package com.example.myapplication.events

import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventField
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.NewEvent
import com.example.myapplication.participations.Participation

import kotlin.math.abs
import kotlin.math.roundToInt

object EventRules {

    // Assumed limits, adjust to whatever the team writes in its report.
    const val MAX_CAPACITY = 1000
    const val MAX_POINTS = 100
    const val MAX_PRICE = 10000.0

    // Shown when the typed text is not a number at all, for example "abc"
    const val CAPACITY_NOT_NUMBER = "Capacity must be a whole number"
    const val POINTS_NOT_NUMBER = "Points must be a whole number"
    const val TARGET_NOT_NUMBER = "Target must be a whole number"
    const val PRICE_NOT_NUMBER = "Price must be a number, for example 30 or 12.50"

    fun validate(event: NewEvent, now: Long = System.currentTimeMillis()): Map<EventField, String> {
        val errors = linkedMapOf<EventField, String>()

        if (event.title.isBlank()) addError(errors, EventField.TITLE, "Title is required")
        if (event.venue.isBlank()) addError(errors, EventField.VENUE, "Venue is required")

        if (event.sessions.isEmpty()) addError(errors, EventField.START, "Add at least one date")
        if (event.startTime <= 0L || event.endTime <= 0L) {
            addError(errors, EventField.START, "Start and end time are required")
        }
        if (event.startTime <= now) addError(errors, EventField.START, "Start time must be in the future")
        if (event.startTime > 0L && event.endTime <= event.startTime) {
            addError(errors, EventField.END, "End time must be after the start time")
        }
        for (session in event.sessions) {
            if (session.startTime <= now) {
                addError(errors, EventField.START, "Every date must be in the future")
            }
            if (session.endTime <= session.startTime) {
                addError(errors, EventField.END, "Each end time must be after its start time")
            }
        }

        // Maximum sign up is optional, 0 (left blank) means there is no limit
        if (event.capacity !in 0..MAX_CAPACITY) {
            addError(errors, EventField.CAPACITY, "Maximum sign up must be between 1 and $MAX_CAPACITY, or blank for no limit")
        }
        if (event.pointsRequested !in 0..MAX_POINTS) {
            addError(errors, EventField.POINTS, "Points requested must be between 0 and $MAX_POINTS")
        }
        if (event.targetParticipants < 1) {
            addError(errors, EventField.TARGET_PARTICIPANTS, "Target participants must be at least 1")
        }
        if (event.category.isBlank()) addError(errors, EventField.CATEGORY, "Pick a category")
        if (event.activityType.isBlank()) addError(errors, EventField.ACTIVITY_TYPE, "Pick an activity type")
        if (event.memberPrice !in 0.0..MAX_PRICE) {
            addError(errors, EventField.MEMBER_PRICE, "Member price must be between 0 and $MAX_PRICE")
        }
        if (!hasAtMostTwoDecimals(event.memberPrice)) {
            addError(errors, EventField.MEMBER_PRICE, "Member price can have at most 2 decimal places")
        }
        if (event.nonMemberPrice !in 0.0..MAX_PRICE) {
            addError(errors, EventField.NON_MEMBER_PRICE, "Non-member price must be between 0 and $MAX_PRICE")
        }
        if (!hasAtMostTwoDecimals(event.nonMemberPrice)) {
            addError(errors, EventField.NON_MEMBER_PRICE, "Non-member price can have at most 2 decimal places")
        }
        return errors
    }

    /**
     * Params: event
     *
     * A draft only needs a title, so the rest can be filled in later. Anything that is filled in
     * still has to be possible: a number in range, a price in RM and sen, an end after its start.
     */
    fun validateDraft(event: NewEvent): Map<EventField, String> {
        val errors = linkedMapOf<EventField, String>()

        if (event.title.isBlank()) addError(errors, EventField.TITLE, "Title is required to save a draft")

        // 0 means not filled in yet
        if (event.capacity < 0 || event.capacity > MAX_CAPACITY) {
            addError(errors, EventField.CAPACITY, "Capacity must be between 0 and $MAX_CAPACITY")
        }
        if (event.pointsRequested !in 0..MAX_POINTS) {
            addError(errors, EventField.POINTS, "Points requested must be between 0 and $MAX_POINTS")
        }
        if (event.targetParticipants < 0) {
            addError(errors, EventField.TARGET_PARTICIPANTS, "Target participants cannot be negative")
        }
        if (event.memberPrice !in 0.0..MAX_PRICE) {
            addError(errors, EventField.MEMBER_PRICE, "Member price must be between 0 and $MAX_PRICE")
        }
        if (!hasAtMostTwoDecimals(event.memberPrice)) {
            addError(errors, EventField.MEMBER_PRICE, "Member price can have at most 2 decimal places")
        }
        if (event.nonMemberPrice !in 0.0..MAX_PRICE) {
            addError(errors, EventField.NON_MEMBER_PRICE, "Non-member price must be between 0 and $MAX_PRICE")
        }
        if (!hasAtMostTwoDecimals(event.nonMemberPrice)) {
            addError(errors, EventField.NON_MEMBER_PRICE, "Non-member price can have at most 2 decimal places")
        }
        for (session in event.sessions) {
            if (session.endTime <= session.startTime) {
                addError(errors, EventField.END, "Each end time must be after its start time")
            }
        }
        return errors
    }

    // Prices are in RM and sen, so 12.50 is fine but 12.345 is not
    private fun hasAtMostTwoDecimals(price: Double): Boolean {
        val sen = price * 100
        val difference = abs(sen - sen.roundToInt())
        return difference < 0.000001
    }

    // Keeps the first error for each field
    private fun addError(errors: LinkedHashMap<EventField, String>, field: EventField, message: String) {
        if (!errors.containsKey(field)) {
            errors[field] = message
        }
    }

    fun hasEpf(files: List<FileUpload>): Boolean {
        for (file in files) {
            if (file.kind == FileKind.EPF) {
                return true
            }
        }
        return false
    }

    // A draft, a pending or a denied event can be edited. Once an event is approved it can never be edited.
    fun canEdit(status: EventStatus): Boolean {
        return status == EventStatus.DRAFT || status == EventStatus.PENDING || status == EventStatus.REJECTED
    }

    /**
     * Params: status, endTime (when the event ends), now
     *
     * True if the event can still be cancelled: it is pending or approved and has not ended yet.
     * An event that is over can not be cancelled.
     */
    fun canCancelAt(status: EventStatus, endTime: Long, now: Long): Boolean {
        return canCancel(status) && now < endTime
    }

    /**
     * Params: event, now
     *
     * True if the event can still be cancelled. See canCancelAt.
     */
    fun canCancelEvent(event: Event, now: Long): Boolean {
        return canCancelAt(event.status, event.endTime, now)
    }

    // A denied event can be sent back for approval, with or without changes
    fun canResubmit(status: EventStatus): Boolean {
        return status == EventStatus.REJECTED
    }

    // Only a draft can be deleted. Once an event is sent for approval it can only be cancelled.
    fun canDelete(status: EventStatus): Boolean {
        return status == EventStatus.DRAFT
    }

    // The status as the club sees it on the event's page, rejected is shown as Denied
    fun statusLabel(status: EventStatus): String {
        if (status == EventStatus.DRAFT) {
            return "Draft"
        }
        if (status == EventStatus.PENDING) {
            return "Pending approval"
        }
        if (status == EventStatus.APPROVED) {
            return "Approved"
        }
        if (status == EventStatus.REJECTED) {
            return "Denied"
        }
        return "Cancelled"
    }

    fun canCancel(status: EventStatus): Boolean =
        status == EventStatus.PENDING || status == EventStatus.APPROVED

    // Marketplace search by title, venue or description (case-insensitive).
    fun search(events: List<Event>, query: String): List<Event> {
        val q = query.trim()
        if (q.isEmpty()) return events
        return events.filter {
            it.title.contains(q, ignoreCase = true) ||
                    it.venue.contains(q, ignoreCase = true) ||
                    it.description.contains(q, ignoreCase = true)
        }
    }

    // An event with no maximum sign up (capacity 0) is never full
    fun isFull(event: Event): Boolean {
        return event.capacity > 0 && event.bookedCount >= event.capacity
    }

    fun isFromClubs(event: Event, clubIds: Set<String>): Boolean {
        return clubIds.isEmpty() || clubIds.contains(event.clubId)
    }

    fun isFromJoinedClubs(event: Event, joinedClubIds: Set<String>): Boolean {
        return joinedClubIds.contains(event.clubId)
    }

    fun isInCategories(event: Event, clubCategories: Map<String, String>, categories: Set<String>): Boolean {
        if (categories.isEmpty()) {
            return true
        }
        val category = clubCategories[event.clubId] ?: return false
        return categories.contains(category)
    }

    fun sortByPopularity(events: List<Event>, mostFirst: Boolean): List<Event> {
        if (mostFirst) {
            return events.sortedByDescending { event -> event.bookedCount }
        }
        return events.sortedBy { event -> event.bookedCount }
    }

    fun sortByRecent(events: List<Event>, newestFirst: Boolean): List<Event> {
        val dated = mutableListOf<Event>()
        val undated = mutableListOf<Event>()
        for (event in events) {
            if (event.createdAt == null) {
                undated.add(event)
            } else {
                dated.add(event)
            }
        }
        var sorted = dated.sortedBy { event -> event.createdAt }
        if (newestFirst) {
            sorted = dated.sortedByDescending { event -> event.createdAt }
        }
        return sorted + undated
    }

    fun isApproved(event: Event): Boolean {
        return event.status == EventStatus.APPROVED
    }

    // The rows of the club's Events page
    fun isDraft(event: Event): Boolean {
        return event.status == EventStatus.DRAFT
    }

    fun isPending(event: Event): Boolean {
        return event.status == EventStatus.PENDING
    }

    fun isDenied(event: Event): Boolean {
        return event.status == EventStatus.REJECTED
    }

    const val EARLY_START_MILLIS = 30 * 60 * 1000L

    fun isOngoing(event: Event, now: Long): Boolean {
        return (event.startTime - EARLY_START_MILLIS <= now && now < event.endTime) && isApproved(event)
    }

    fun isUpcoming(event: Event, now: Long): Boolean {
        return (now < event.startTime - EARLY_START_MILLIS) && isApproved(event)
    }

    fun isNotEnded(event: Event, now: Long): Boolean {
        return now < event.endTime && isApproved(event)
    }

    fun isStillRegistered(participation: Participation, event: Event, now: Long): Boolean {
        return participation.eventId == event.id && now < event.endTime
    }

    fun isPreviouslyJoined(participation: Participation, event: Event, now: Long): Boolean {
        return participation.eventId == event.id && participation.attended && event.endTime <= now
    }

    fun didNotAttend(participation: Participation, event: Event, now: Long): Boolean {
        return participation.eventId == event.id && !participation.attended && event.endTime <= now
    }

    fun isPrevious(event: Event, now: Long): Boolean {
        return (event.endTime <= now) && isApproved(event)
    }
}