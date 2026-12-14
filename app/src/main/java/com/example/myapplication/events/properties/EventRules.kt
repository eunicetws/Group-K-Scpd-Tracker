package com.example.myapplication.events.properties



object EventRules {

    // Assumed limits, adjust to whatever the team writes in its report.
    const val MAX_CAPACITY = 1000
    const val MAX_POINTS = 100

    // S11: how long a student has to stay to earn the points, unless the club sets another time
    const val DEFAULT_MINIMUM_MINUTES = 20
    const val MAX_MINIMUM_MINUTES = 24 * 60
    const val MINIMUM_NOT_NUMBER = "Minimum stay must be a whole number of minutes"
    const val MINIMUM_OUT_OF_RANGE = "Minimum stay must be between 1 and $MAX_MINIMUM_MINUTES minutes"

    // Shown when the typed text is not a number at all, for example "abc"
    const val CAPACITY_NOT_NUMBER = "Capacity must be a whole number"
    const val POINTS_NOT_NUMBER = "Points must be a whole number"
    const val TARGET_NOT_NUMBER = "Target must be a whole number"

    /**
     * Checks every rule an event must meet before it is sent for approval:
     * title, venue, dates in the future, numbers in range, category and activity type.
     *
     * @param event The event filled in on the form.
     * @param now The time to check the dates against, in milliseconds.
     * @return Each wrong field with its message, empty if the event can be sent.
     */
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
        if (event.minimumMinutes !in 1..MAX_MINIMUM_MINUTES) {
            addError(errors, EventField.MINIMUM_MINUTES, MINIMUM_OUT_OF_RANGE)
        }
        if (event.targetParticipants < 1) {
            addError(errors, EventField.TARGET_PARTICIPANTS, "Target participants must be at least 1")
        }
        if (event.category.isBlank()) addError(errors, EventField.CATEGORY, "Pick a category")
        if (event.activityType.isBlank()) addError(errors, EventField.ACTIVITY_TYPE, "Pick an activity type")
        return errors
    }

    /**
     * A draft only needs a title, so the rest can be filled in later. Anything that is filled in
     * still has to be possible: a number in range, an end after its start.
     *
     * @param event The event shown.
     * @return Each wrong field with its message, empty if the draft can be saved.
     */
    fun validateDraft(event: NewEvent): Map<EventField, String> {
        val errors = linkedMapOf<EventField, String>()

        if (event.title.isBlank()) addError(errors, EventField.TITLE, "Title is required to save a draft")

        // 0 means not filled in yet
        if (event.capacity !in 0..MAX_CAPACITY) {
            addError(errors, EventField.CAPACITY, "Capacity must be between 0 and $MAX_CAPACITY")
        }
        if (event.pointsRequested !in 0..MAX_POINTS) {
            addError(errors, EventField.POINTS, "Points requested must be between 0 and $MAX_POINTS")
        }
        if (event.minimumMinutes !in 1..MAX_MINIMUM_MINUTES) {
            addError(errors, EventField.MINIMUM_MINUTES, MINIMUM_OUT_OF_RANGE)
        }
        if (event.targetParticipants < 0) {
            addError(errors, EventField.TARGET_PARTICIPANTS, "Target participants cannot be negative")
        }
        for (session in event.sessions) {
            if (session.endTime <= session.startTime) {
                addError(errors, EventField.END, "Each end time must be after its start time")
            }
        }
        return errors
    }

    // Keeps the first error for each field
    private fun addError(errors: LinkedHashMap<EventField, String>, field: EventField, message: String) {
        if (!errors.containsKey(field)) {
            errors[field] = message
        }
    }

    /**
     * Checks whether an EPF was uploaded.
     *
     * @param files The event's files.
     * @return True if one of them is an EPF.
     */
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
     * True if the event can still be cancelled: it is pending or approved and has not ended yet.
     * An event that is over can not be cancelled.
     *
     * @param status The event's status.
     * @param endTime When the event ends.
     * @param now The time to check against, in milliseconds.
     * @return True if it is pending or approved and has not ended yet.
     */
    fun canCancelAt(status: EventStatus, endTime: Long, now: Long): Boolean {
        return canCancel(status) && now < endTime
    }

    /**
     * True if the event can still be cancelled. See canCancelAt.
     *
     * @param event The event shown.
     * @param now The time to check against, in milliseconds.
     * @return True if the event can still be cancelled.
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

    /**
     * Checks whether an event with this status can be cancelled, without looking at the time.
     *
     * @param status The event's status.
     * @return True if it is pending or approved.
     */
    fun canCancel(status: EventStatus): Boolean =
        status == EventStatus.PENDING || status == EventStatus.APPROVED

    // An event with no maximum sign up (capacity 0) is never full
    fun isFull(event: Event): Boolean {
        return event.capacity > 0 && event.bookedCount >= event.capacity
    }

    /**
     * Checks whether an event belongs to one of the picked clubs.
     *
     * @param event The event to check.
     * @param clubIds The picked clubs, empty for all clubs.
     * @return True if no clubs are picked or the event's club is one of them.
     */
    fun isFromClubs(event: Event, clubIds: Set<String>): Boolean {
        return clubIds.isEmpty() || clubIds.contains(event.clubId)
    }

    /**
     * Checks whether an event is from a club the user has joined.
     *
     * @param event The event to check.
     * @param joinedClubIds The clubs the user is a member of.
     * @return True if the event's club is one of them.
     */
    fun isFromJoinedClubs(event: Event, joinedClubIds: Set<String>): Boolean {
        return joinedClubIds.contains(event.clubId)
    }

    /**
     * Checks whether an event's club is in one of the picked categories.
     *
     * @param event The event to check.
     * @param clubCategories Each club's category, by club id.
     * @param categories The picked categories, empty for all.
     * @return True if no categories are picked or the club's category is one of them.
     */
    fun isInCategories(event: Event, clubCategories: Map<String, String>, categories: Set<String>): Boolean {
        if (categories.isEmpty()) {
            return true
        }
        val category = clubCategories[event.clubId] ?: return false
        return categories.contains(category)
    }

    /**
     * Sorts events by when they were posted. Events with no posted time go last.
     *
     * @param events The events to sort.
     * @param newestFirst True for newest first, false for oldest first.
     * @return The sorted events.
     */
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

    /**
     * @param event The event to check.
     * @return True if the event is approved.
     */
    fun isApproved(event: Event): Boolean {
        return event.status == EventStatus.APPROVED
    }

    // The rows of the club's Events page
    fun isDraft(event: Event): Boolean {
        return event.status == EventStatus.DRAFT
    }

    /**
     * @param event The event to check.
     * @return True if the event is waiting for approval.
     */
    fun isPending(event: Event): Boolean {
        return event.status == EventStatus.PENDING
    }

    /**
     * @param event The event to check.
     * @return True if the admin denied the event.
     */
    fun isDenied(event: Event): Boolean {
        return event.status == EventStatus.REJECTED
    }

    const val EARLY_START_MILLIS = 30 * 60 * 1000L

    /**
     * Checks whether an approved event is happening now. It counts from 30 minutes before the start,
     * so students can check in early.
     *
     * @param event The event to check.
     * @param now The current time, in milliseconds.
     * @return True if it is approved and now is between 30 minutes before the start and the end.
     */
    fun isOngoing(event: Event, now: Long): Boolean {
        return (event.startTime - EARLY_START_MILLIS <= now && now < event.endTime) && isApproved(event)
    }

    /**
     * Checks whether an approved event has not started yet (more than 30 minutes before the start).
     *
     * @param event The event to check.
     * @param now The current time, in milliseconds.
     * @return True if it is approved and still more than 30 minutes away.
     */
    fun isUpcoming(event: Event, now: Long): Boolean {
        return (now < event.startTime - EARLY_START_MILLIS) && isApproved(event)
    }

    /**
     * @param event The event to check.
     * @param now The current time, in milliseconds.
     * @return True if the event is approved and has not ended yet.
     */
    fun isNotEnded(event: Event, now: Long): Boolean {
        return now < event.endTime && isApproved(event)
    }

    /**
     * Checks whether a sign-up is for this event and the event has not ended, for the profile's registered events.
     *
     * @param participation The user's sign-up.
     * @param event The event to check.
     * @param now The current time, in milliseconds.
     * @return True if the sign-up is for this event and it has not ended.
     */
    fun isStillRegistered(participation: Participants, event: Event, now: Long): Boolean {
        return participation.eventId == event.id && now < event.endTime
    }

    /**
     * Checks whether the user took part in this event and it is over, for the profile's previously joined events.
     *
     * @param participation The user's sign-up.
     * @param event The event to check.
     * @param now The current time, in milliseconds.
     * @return True if the user signed in and out and the event has ended.
     */
    fun isPreviouslyJoined(participation: Participants, event: Event, now: Long): Boolean {
        return participation.eventId == event.id && participation.isComplete && event.endTime <= now
    }

    /**
     * Checks whether the user signed up for this event but did not come, and it is over.
     *
     * @param participation The user's sign-up.
     * @param event The event to check.
     * @param now The current time, in milliseconds.
     * @return True if the user did not attend and the event has ended.
     */
    fun didNotAttend(participation: Participants, event: Event, now: Long): Boolean {
        return participation.eventId == event.id && !participation.attended && event.endTime <= now
    }

    /**
     * @param event The event to check.
     * @param now The current time, in milliseconds.
     * @return True if the event is approved and has ended.
     */
    fun isPrevious(event: Event, now: Long): Boolean {
        return (event.endTime <= now) && isApproved(event)
    }
}