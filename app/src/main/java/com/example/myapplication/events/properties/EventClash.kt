/*
 * Event clashes: whether two events overlap in time, so a student can not book both.
 * No Firebase or Android in this file, so it can be unit tested.
 */
package com.example.myapplication.events.properties

/**
 * The rules for events that overlap.
 */
object EventClash {

    /**
     * Gets the times an event takes place. With sessions each session counts on its own, so the gap between two
     * sessions is free. Without any, the event's start and end time are used.
     *
     * @param event The event.
     * @return The times the event takes place.
     */
    fun slotsOf(event: Event): List<EventSession> {
        if (event.sessions.isEmpty()) {
            return listOf(EventSession(event.startTime, event.endTime))
        }
        return event.sessions
    }

    /**
     * Checks whether two events overlap. An event that starts the moment another ends does not clash.
     *
     * @param first One event.
     * @param second The other event.
     * @return True if any time of one runs into a time of the other.
     */
    fun overlaps(first: Event, second: Event): Boolean {
        for (a in slotsOf(first)) {
            for (b in slotsOf(second)) {
                if (a.startTime < b.endTime && b.startTime < a.endTime) {
                    return true
                }
            }
        }
        return false
    }

    /**
     * Finds an event the student already booked that overlaps the one they want to book.
     *
     * @param wanted The event the student wants to book.
     * @param booked The events the student already booked.
     * @return The first one that clashes, or null if there is none.
     */
    fun findClash(wanted: Event, booked: List<Event>): Event? {
        return booked.firstOrNull { it.id != wanted.id && overlaps(wanted, it) }
    }
}