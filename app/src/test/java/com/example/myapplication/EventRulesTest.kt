package com.example.myapplication

import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventField
import com.example.myapplication.events.EventRules
import com.example.myapplication.events.properties.EventSession
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.NewEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventRulesTest {

    private val hour = 60 * 60 * 1000L
    private val now = 1_000_000_000L

    // An event that passes every rule, each test changes one thing
    private val validEvent = NewEvent(
        title = "Music Festival",
        description = "A day of music",
        venue = "F3C09",
        startTime = now + hour,
        endTime = now + 2 * hour,
        capacity = 50,
        pointsRequested = 2,
        sessions = listOf(EventSession(now + hour, now + 2 * hour)),
        memberPrice = 12.50,
        nonMemberPrice = 20.0,
        targetParticipants = 40,
        category = "Music",
        activityType = "Festive"
    )

    private fun event(
        id: String,
        title: String = "Event",
        venue: String = "Hall",
        description: String = "",
        capacity: Int = 40,
        bookedCount: Int = 0,
        status: EventStatus = EventStatus.APPROVED
    ): Event {
        return Event(
            id = id,
            title = title,
            venue = venue,
            description = description,
            capacity = capacity,
            bookedCount = bookedCount,
            status = status
        )
    }

    private fun ids(events: List<Event>): List<String> {
        val result = mutableListOf<String>()
        for (event in events) {
            result.add(event.id)
        }
        return result
    }

    // ---------- canEdit and canCancel ----------

    // A draft, a pending and a denied event can be edited, approved events are locked
    @Test
    fun draftPendingAndDeniedEvent_canBeEdited() {
        assertTrue(EventRules.canEdit(EventStatus.DRAFT))
        assertTrue(EventRules.canEdit(EventStatus.PENDING))
        assertTrue(EventRules.canEdit(EventStatus.REJECTED))
    }

    @Test
    fun approvedAndCancelledEvent_cannotBeEdited() {
        assertFalse(EventRules.canEdit(EventStatus.APPROVED))
        assertFalse(EventRules.canEdit(EventStatus.CANCELLED))
    }

    // only a denied event goes back for approval, the others are already waiting, decided or never sent
    @Test
    fun onlyDeniedEvent_canBeResubmitted() {
        assertTrue(EventRules.canResubmit(EventStatus.REJECTED))
        assertFalse(EventRules.canResubmit(EventStatus.DRAFT))
        assertFalse(EventRules.canResubmit(EventStatus.PENDING))
        assertFalse(EventRules.canResubmit(EventStatus.APPROVED))
        assertFalse(EventRules.canResubmit(EventStatus.CANCELLED))
    }

    // a denied event was decided on, so it is neither cancelled nor deleted
    @Test
    fun deniedEvent_cannotBeCancelledOrDeleted() {
        assertFalse(EventRules.canCancel(EventStatus.REJECTED))
        assertFalse(EventRules.canDelete(EventStatus.REJECTED))
    }

    // a draft was never sent, so there is nothing to cancel
    @Test
    fun draftEvent_cannotBeCancelled() {
        assertFalse(EventRules.canCancel(EventStatus.DRAFT))
    }

    // ---------- cancelling an event that is over ----------

    private fun eventEndingAt(endTime: Long, status: EventStatus = EventStatus.APPROVED): Event {
        return Event(id = "1", startTime = endTime - 2 * hour, endTime = endTime, status = status)
    }

    @Test
    fun eventNotOverYet_canBeCancelled() {
        assertTrue(EventRules.canCancelEvent(eventEndingAt(now + hour), now))
        assertTrue(EventRules.canCancelEvent(eventEndingAt(now + hour, EventStatus.PENDING), now))
    }

    // an event that has started but not ended can still be cancelled
    @Test
    fun eventThatHasStartedButNotEnded_canBeCancelled() {
        assertTrue(EventRules.canCancelEvent(eventEndingAt(now + 1), now))
    }

    @Test
    fun eventThatEndedExactlyNow_cannotBeCancelled() {
        assertFalse(EventRules.canCancelEvent(eventEndingAt(now), now))
    }

    @Test
    fun pastEvent_cannotBeCancelled() {
        assertFalse(EventRules.canCancelEvent(eventEndingAt(now - hour), now))
        assertFalse(EventRules.canCancelEvent(eventEndingAt(now - hour, EventStatus.PENDING), now))
    }

    @Test
    fun eventThatCannotBeCancelledByStatus_cannotBeCancelledEvenIfNotOver() {
        assertFalse(EventRules.canCancelEvent(eventEndingAt(now + hour, EventStatus.REJECTED), now))
        assertFalse(EventRules.canCancelEvent(eventEndingAt(now + hour, EventStatus.CANCELLED), now))
        assertFalse(EventRules.canCancelEvent(eventEndingAt(now + hour, EventStatus.DRAFT), now))
    }

    // once sent for approval an event can only be cancelled, not deleted
    @Test
    fun onlyDraft_canBeDeleted() {
        assertTrue(EventRules.canDelete(EventStatus.DRAFT))
        assertFalse(EventRules.canDelete(EventStatus.PENDING))
        assertFalse(EventRules.canDelete(EventStatus.APPROVED))
        assertFalse(EventRules.canDelete(EventStatus.REJECTED))
        assertFalse(EventRules.canDelete(EventStatus.CANCELLED))
    }

    @Test
    fun statusLabels_areShownToTheClub() {
        assertEquals("Draft", EventRules.statusLabel(EventStatus.DRAFT))
        assertEquals("Pending approval", EventRules.statusLabel(EventStatus.PENDING))
        assertEquals("Approved", EventRules.statusLabel(EventStatus.APPROVED))
        assertEquals("Denied", EventRules.statusLabel(EventStatus.REJECTED))
        assertEquals("Cancelled", EventRules.statusLabel(EventStatus.CANCELLED))
    }

    @Test
    fun pendingAndApprovedEvent_canBeCancelled() {
        assertTrue(EventRules.canCancel(EventStatus.PENDING))
        assertTrue(EventRules.canCancel(EventStatus.APPROVED))
    }

    @Test
    fun rejectedAndCancelledEvent_cannotBeCancelled() {
        assertFalse(EventRules.canCancel(EventStatus.REJECTED))
        assertFalse(EventRules.canCancel(EventStatus.CANCELLED))
    }

    // ---------- rows of the club's Events page ----------

    @Test
    fun draftEvent_isOnlyInDrafts() {
        val draft = event("1", status = EventStatus.DRAFT)

        assertTrue(EventRules.isDraft(draft))
        assertFalse(EventRules.isPending(draft))
        assertFalse(EventRules.isApproved(draft))
        assertFalse(EventRules.isDenied(draft))
    }

    @Test
    fun pendingEvent_isOnlyInPendingApproval() {
        val pending = event("1", status = EventStatus.PENDING)

        assertTrue(EventRules.isPending(pending))
        assertFalse(EventRules.isDraft(pending))
        assertFalse(EventRules.isApproved(pending))
        assertFalse(EventRules.isDenied(pending))
    }

    @Test
    fun rejectedEvent_isOnlyInDenied() {
        val rejected = event("1", status = EventStatus.REJECTED)

        assertTrue(EventRules.isDenied(rejected))
        assertFalse(EventRules.isDraft(rejected))
        assertFalse(EventRules.isPending(rejected))
        assertFalse(EventRules.isApproved(rejected))
    }

    // a cancelled event is in none of the four rows
    @Test
    fun cancelledEvent_isInNoRow() {
        val cancelled = event("1", status = EventStatus.CANCELLED)

        assertFalse(EventRules.isDraft(cancelled))
        assertFalse(EventRules.isPending(cancelled))
        assertFalse(EventRules.isApproved(cancelled))
        assertFalse(EventRules.isDenied(cancelled))
    }

    // ---------- isFull ----------

    @Test
    fun oneSpotLeft_isNotFull() {
        assertFalse(EventRules.isFull(event("1", capacity = 40, bookedCount = 39)))
    }

    @Test
    fun bookedEqualsCapacity_isFull() {
        assertTrue(EventRules.isFull(event("1", capacity = 40, bookedCount = 40)))
    }

    @Test
    fun bookedOverCapacity_isFull() {
        assertTrue(EventRules.isFull(event("1", capacity = 40, bookedCount = 41)))
    }

    // no maximum sign up, so the event never fills up
    @Test
    fun noMaximumSignUp_isNeverFull() {
        assertFalse(EventRules.isFull(event("1", capacity = 0, bookedCount = 0)))
        assertFalse(EventRules.isFull(event("1", capacity = 0, bookedCount = 500)))
    }

    // ---------- search ----------

    private val chess = event("chess", title = "Chess Night", venue = "Hall A", description = "Bring a board")
    private val hackathon = event("hack", title = "Hackathon", venue = "Lab 3", description = "Build an app")
    private val allEvents = listOf(chess, hackathon)

    @Test
    fun search_matchesTitle() {
        assertEquals(listOf("chess"), ids(EventRules.search(allEvents, "Chess")))
    }

    @Test
    fun search_matchesVenue() {
        assertEquals(listOf("hack"), ids(EventRules.search(allEvents, "Lab")))
    }

    @Test
    fun search_matchesDescription() {
        assertEquals(listOf("chess"), ids(EventRules.search(allEvents, "board")))
    }

    @Test
    fun search_ignoresUpperAndLowerCase() {
        assertEquals(listOf("hack"), ids(EventRules.search(allEvents, "HACKATHON")))
    }

    @Test
    fun search_ignoresSpacesAroundTheQuery() {
        assertEquals(listOf("hack"), ids(EventRules.search(allEvents, "  hackathon  ")))
    }

    @Test
    fun blankSearch_keepsEveryEvent() {
        assertEquals(listOf("chess", "hack"), ids(EventRules.search(allEvents, "")))
        assertEquals(listOf("chess", "hack"), ids(EventRules.search(allEvents, "   ")))
    }

    @Test
    fun search_withNoMatch_givesNothing() {
        assertTrue(EventRules.search(allEvents, "karaoke").isEmpty())
    }

    // ---------- validate ----------

    @Test
    fun validEvent_hasNoErrors() {
        assertTrue(EventRules.validate(validEvent, now).isEmpty())
    }

    @Test
    fun blankTitleVenueCategoryAndActivityType_areRequired() {
        val errors = EventRules.validate(
            validEvent.copy(title = " ", venue = "", category = "", activityType = ""),
            now
        )
        assertEquals("Title is required", errors[EventField.TITLE])
        assertEquals("Venue is required", errors[EventField.VENUE])
        assertEquals("Pick a category", errors[EventField.CATEGORY])
        assertEquals("Pick an activity type", errors[EventField.ACTIVITY_TYPE])
    }

    // maximum sign up is optional: blank (0) means no limit, otherwise 1 to 1000
    @Test
    fun capacityBoundaries() {
        val negative = EventRules.validate(validEvent.copy(capacity = -1), now)
        val zero = EventRules.validate(validEvent.copy(capacity = 0), now)
        val one = EventRules.validate(validEvent.copy(capacity = 1), now)
        val max = EventRules.validate(validEvent.copy(capacity = EventRules.MAX_CAPACITY), now)
        val overMax = EventRules.validate(validEvent.copy(capacity = EventRules.MAX_CAPACITY + 1), now)

        assertTrue(negative.containsKey(EventField.CAPACITY))
        assertFalse(zero.containsKey(EventField.CAPACITY))
        assertFalse(one.containsKey(EventField.CAPACITY))
        assertFalse(max.containsKey(EventField.CAPACITY))
        assertTrue(overMax.containsKey(EventField.CAPACITY))
    }

    // points must be 0 to 100, 0 means no s-CPD
    @Test
    fun pointsBoundaries() {
        val negative = EventRules.validate(validEvent.copy(pointsRequested = -1), now)
        val zero = EventRules.validate(validEvent.copy(pointsRequested = 0), now)
        val max = EventRules.validate(validEvent.copy(pointsRequested = EventRules.MAX_POINTS), now)
        val overMax = EventRules.validate(validEvent.copy(pointsRequested = EventRules.MAX_POINTS + 1), now)

        assertTrue(negative.containsKey(EventField.POINTS))
        assertFalse(zero.containsKey(EventField.POINTS))
        assertFalse(max.containsKey(EventField.POINTS))
        assertTrue(overMax.containsKey(EventField.POINTS))
    }

    @Test
    fun targetParticipants_mustBeAtLeastOne() {
        val zero = EventRules.validate(validEvent.copy(targetParticipants = 0), now)
        val one = EventRules.validate(validEvent.copy(targetParticipants = 1), now)

        assertTrue(zero.containsKey(EventField.TARGET_PARTICIPANTS))
        assertFalse(one.containsKey(EventField.TARGET_PARTICIPANTS))
    }

    @Test
    fun freeAndTwoDecimalPrices_areAllowed() {
        val errors = EventRules.validate(validEvent.copy(memberPrice = 0.0, nonMemberPrice = 12.50), now)

        assertFalse(errors.containsKey(EventField.MEMBER_PRICE))
        assertFalse(errors.containsKey(EventField.NON_MEMBER_PRICE))
    }

    // 12.345 has 3 decimal places, RM only has sen
    @Test
    fun threeDecimalPlacePrice_isNotAllowed() {
        val errors = EventRules.validate(validEvent.copy(memberPrice = 12.345, nonMemberPrice = 12.345), now)

        assertEquals("Member price can have at most 2 decimal places", errors[EventField.MEMBER_PRICE])
        assertEquals("Non-member price can have at most 2 decimal places", errors[EventField.NON_MEMBER_PRICE])
    }

    @Test
    fun negativePrice_isNotAllowed() {
        val errors = EventRules.validate(validEvent.copy(memberPrice = -1.0), now)

        assertTrue(errors.containsKey(EventField.MEMBER_PRICE))
    }

    @Test
    fun priceOverMaximum_isNotAllowed() {
        val atMax = EventRules.validate(validEvent.copy(nonMemberPrice = EventRules.MAX_PRICE), now)
        val overMax = EventRules.validate(validEvent.copy(nonMemberPrice = EventRules.MAX_PRICE + 0.01), now)

        assertFalse(atMax.containsKey(EventField.NON_MEMBER_PRICE))
        assertTrue(overMax.containsKey(EventField.NON_MEMBER_PRICE))
    }

    @Test
    fun startInThePast_isNotAllowed() {
        val errors = EventRules.validate(validEvent.copy(startTime = now - 1), now)

        assertEquals("Start time must be in the future", errors[EventField.START])
    }

    @Test
    fun startExactlyNow_isNotAllowed() {
        val errors = EventRules.validate(validEvent.copy(startTime = now), now)

        assertTrue(errors.containsKey(EventField.START))
    }

    @Test
    fun endBeforeStart_isNotAllowed() {
        val errors = EventRules.validate(validEvent.copy(endTime = validEvent.startTime - 1), now)

        assertEquals("End time must be after the start time", errors[EventField.END])
    }

    @Test
    fun endSameAsStart_isNotAllowed() {
        val errors = EventRules.validate(validEvent.copy(endTime = validEvent.startTime), now)

        assertTrue(errors.containsKey(EventField.END))
    }

    @Test
    fun noDates_asksForAtLeastOneDate() {
        val errors = EventRules.validate(validEvent.copy(sessions = emptyList()), now)

        assertEquals("Add at least one date", errors[EventField.START])
    }

    @Test
    fun oneSessionInThePast_isNotAllowed() {
        val past = EventSession(now - 2 * hour, now - hour)
        val errors = EventRules.validate(validEvent.copy(sessions = validEvent.sessions + past), now)

        assertEquals("Every date must be in the future", errors[EventField.START])
    }

    @Test
    fun sessionEndingBeforeItStarts_isNotAllowed() {
        val backwards = EventSession(now + 3 * hour, now + 2 * hour)
        val errors = EventRules.validate(validEvent.copy(sessions = listOf(backwards)), now)

        assertEquals("Each end time must be after its start time", errors[EventField.END])
    }

    // ---------- validateDraft ----------

    // everything except the title is still empty
    private val titleOnlyDraft = NewEvent(
        title = "Music Festival",
        description = "",
        venue = "",
        startTime = 0L,
        endTime = 0L,
        capacity = 0,
        pointsRequested = 0
    )

    @Test
    fun draftWithOnlyATitle_hasNoErrors() {
        assertTrue(EventRules.validateDraft(titleOnlyDraft).isEmpty())
    }

    @Test
    fun draftWithoutATitle_isNotAllowed() {
        val errors = EventRules.validateDraft(titleOnlyDraft.copy(title = "  "))

        assertEquals("Title is required to save a draft", errors[EventField.TITLE])
    }

    // a draft may have dates in the past, they are checked when it is submitted
    @Test
    fun draftWithDatesInThePast_isAllowed() {
        val past = EventSession(now - 2 * hour, now - hour)
        val errors = EventRules.validateDraft(titleOnlyDraft.copy(sessions = listOf(past)))

        assertTrue(errors.isEmpty())
    }

    @Test
    fun draftWithSessionEndingBeforeItStarts_isNotAllowed() {
        val backwards = EventSession(now + 3 * hour, now + 2 * hour)
        val errors = EventRules.validateDraft(titleOnlyDraft.copy(sessions = listOf(backwards)))

        assertEquals("Each end time must be after its start time", errors[EventField.END])
    }

    @Test
    fun draftNumbers_stillNeedToBeInRange() {
        val errors = EventRules.validateDraft(
            titleOnlyDraft.copy(
                capacity = EventRules.MAX_CAPACITY + 1,
                pointsRequested = EventRules.MAX_POINTS + 1,
                targetParticipants = -1
            )
        )

        assertTrue(errors.containsKey(EventField.CAPACITY))
        assertTrue(errors.containsKey(EventField.POINTS))
        assertTrue(errors.containsKey(EventField.TARGET_PARTICIPANTS))
    }

    @Test
    fun draftPrices_stillNeedToBeInRsAndSen() {
        val errors = EventRules.validateDraft(
            titleOnlyDraft.copy(memberPrice = 12.345, nonMemberPrice = -1.0)
        )

        assertTrue(errors.containsKey(EventField.MEMBER_PRICE))
        assertTrue(errors.containsKey(EventField.NON_MEMBER_PRICE))
    }

    // Two things wrong with START, the first message is the one that stays
    @Test
    fun firstErrorOfAFieldIsKept() {
        val errors = EventRules.validate(
            validEvent.copy(startTime = now - 1, sessions = emptyList()),
            now
        )

        assertEquals("Add at least one date", errors[EventField.START])
    }
}
