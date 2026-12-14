package com.example.myapplication.events.properties

import java.util.Date

/**
 * One document of the participations collection: a user's link to an event.
 *
 * @property uid Id of the user who signed up.
 * @property eventId Id of the event.
 * @property registeredAt When the user signed up, or null if it was not saved.
 * @property attended True once the user is marked as a participant of the event.
 * @property checkIn When the participant checked in, or null if it was not saved.
 * @property checkOut When the participant checked out, or null if it was not saved.
 */
data class Participants(
    val uid: String,
    val eventId: String,
    val registeredAt: Date? = null,
    val attended: Boolean = false,
    val checkIn: Date? = null,
    val checkOut: Date? = null,
    // Why an admin invalidated the attendance, or null
    val invalidReason: String? = null
) {
    /** True once signed in and signed out, only then does the person count as a participant. */
    val isComplete: Boolean
        get() = checkIn != null && checkOut != null
}

/**
 * One person who signed up for an event, with what is known about them.
 *
 * @property uid Id of the user.
 * @property name Name of the user, or a dash if it could not be read.
 * @property studentId Student ID of the user, or a dash if it could not be read.
 * @property course Full name of the user's course, for example Computer Science, or blank if it is not known.
 * @property isClubMember True if the user is a member or committee of the club that holds the event.
 * @property attended True once the user is marked as a participant of the event.
 * @property checkIn When the user checked in, in milliseconds, or null if it was not saved.
 * @property checkOut When the user checked out, in milliseconds, or null if it was not saved.
 */
data class SignUps(
    val uid: String,
    val name: String,
    val studentId: String,
    val course: String,
    val isClubMember: Boolean,
    val attended: Boolean,
    val checkIn: Long?,
    val checkOut: Long?
) {
    /** True once signed in and signed out, only then does the person count as a participant. */
    val isComplete: Boolean
        get() = checkIn != null && checkOut != null
}


/**
 * The numbers shown on the Event Statistics page.
 *
 * @property signUps How many people signed up for the event.
 * @property memberSignUpPercent Percent of the sign-ups who are in the club.
 * @property nonMemberSignUpPercent Percent of the sign-ups who are not in the club.
 * @property signUpsByCourse How many sign-ups there are for each course, for the first pie.
 * @property participants How many people attended the event.
 * @property targetParticipants How many participants the event aimed for.
 * @property memberParticipantPercent Percent of the participants who are in the club.
 * @property nonMemberParticipantPercent Percent of the participants who are not in the club.
 * @property participantsByCourse How many participants there are for each course, for the second pie.
 * @property signUpsParticipatedPercent Participants as a percent of the sign-ups.
 * @property targetReachedPercent Participants as a percent of the target participants.
 * @property averageCheckIn Average check in time of day like 20:10, or a dash if nobody has one.
 * @property averageCheckOut Average check out time of day like 22:30, or a dash if nobody has one.
 */
data class EventStats(
    val signUps: Int,
    val memberSignUpPercent: Int,
    val nonMemberSignUpPercent: Int,
    val signUpsByCourse: Map<String, Int>,
    val participants: Int,
    val targetParticipants: Int,
    val memberParticipantPercent: Int,
    val nonMemberParticipantPercent: Int,
    val participantsByCourse: Map<String, Int>,
    val signUpsParticipatedPercent: Int,
    val targetReachedPercent: Int,
    val averageCheckIn: String,
    val averageCheckOut: String
)