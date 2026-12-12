/*
 * User: what the Profile page shows, and the rules of its View As switch.
 * No Firebase in this file, so it can be unit tested. The Profile page and View As use these.
 */
package com.example.myapplication.user

import com.example.myapplication.Role
import com.example.myapplication.clubs.Membership
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.events.properties.Participants
import com.example.myapplication.login.authentication.UserDetails

/**
 * The user's details as the Profile page shows them.
 *
 * @property name The user's name.
 * @property studentID The student ID.
 * @property libraryNumber The library number.
 * @property courseName The course's full name, not its id.
 * @property year The year of study.
 * @property scpdPoints The sCPD points earned.
 * @property totalEvents How many events the user joined.
 * @property schoolName The school's full name, for example School of Computer Science, not its id.
 */
data class ProfileInfo(
    val name: String,
    val studentID: String,
    val libraryNumber: String,
    val courseName: String,
    val year: String,
    val scpdPoints: Long,
    val totalEvents: Long,
    val schoolName: String = "-"
)

/**
 * The rules of the Profile page and the View As switch.
 *
 * @property NOT_SAVED Shown for a detail that is not saved for the user.
 * @property CHOOSE_CLUB Shown in the club dropdown before a club is chosen.
 * @property PICK_CLUB Shown when Committee is pressed by someone on the committee of more than one club.
 * @property SWITCH_FAILED Shown when a switch fails and nothing says why.
 */
object ProfileRules {

    const val NOT_SAVED = "-"
    const val CHOOSE_CLUB = "Choose a club"
    const val PICK_CLUB = "Pick a club from the dropdown"
    const val SWITCH_FAILED = "Could not switch role"

    /**
     * Turns the saved details into what the Profile page shows. The course and school are saved as ids, so their
     * names are NOT_SAVED until the page has looked them up.
     *
     * @param details The details saved for the user.
     * @return The details to show, with NOT_SAVED for each one that is missing.
     */
    fun profileInfo(details: UserDetails): ProfileInfo {
        return ProfileInfo(
            name = details.name ?: NOT_SAVED,
            studentID = details.studentId ?: NOT_SAVED,
            libraryNumber = details.libraryNumber ?: NOT_SAVED,
            courseName = NOT_SAVED,
            year = details.year?.toString() ?: NOT_SAVED,
            scpdPoints = details.scpdPoints,
            totalEvents = details.totalEvents
        )
    }

    /**
     * Finds the user's sign-up for an event.
     *
     * @param participants The user's sign-ups.
     * @param event The event.
     * @return The sign-up, or null if the user did not sign up for this event.
     */
    fun participationFor(participants: List<Participants>, event: Event): Participants? {
        for (participation in participants) {
            if (participation.eventId == event.id) {
                return participation
            }
        }
        return null
    }

    /**
     * Checks whether an event belongs in "Events you have Registered".
     *
     * @param participant The user's sign-ups.
     * @param event The event.
     * @param now The time to check against, in milliseconds.
     * @return True if the user signed up and still counts as registered (see EventRules.isStillRegistered).
     */
    fun isRegistered(participant: List<Participants>, event: Event, now: Long): Boolean {
        val participation = participationFor(participant, event) ?: return false
        return EventRules.isStillRegistered(participation, event, now)
    }

    /**
     * Checks whether an event belongs in "Events You Have Previously Joined".
     *
     * @param participants The user's sign-ups.
     * @param event The event.
     * @param now The time to check against, in milliseconds.
     * @return True if the user signed up and counts as having joined it (see EventRules.isPreviouslyJoined).
     */
    fun isPreviouslyJoined(participants: List<Participants>, event: Event, now: Long): Boolean {
        val participation = participationFor(participants, event) ?: return false
        return EventRules.isPreviouslyJoined(participation, event, now)
    }

    /**
     * Makes the options of the club dropdown.
     *
     * @param committeeClubs The clubs the user is committee of.
     * @param clubNames Each club's name by its id.
     * @return One name for each club, in the same order. A club whose name is not known shows its id.
     */
    fun clubOptions(committeeClubs: List<Membership>, clubNames: Map<String, String>): List<String> {
        val options = mutableListOf<String>()
        for ((_, clubId) in committeeClubs) {
            options.add(clubNames[clubId] ?: clubId)
        }
        return options
    }

    /**
     * Finds the name of the club the user is acting for, to show in the dropdown.
     *
     * @param committeeClubs The clubs the user is committee of.
     * @param clubNames Each club's name by its id.
     * @param clubId The club the user is acting for, or null for none.
     * @return The club's name, or its id if the name is not known, or null if it is not one of the committee clubs.
     */
    fun selectedClubName(
        committeeClubs: List<Membership>,
        clubNames: Map<String, String>,
        clubId: String?
    ): String? {
        for ((_, clubId1) in committeeClubs) {
            if (clubId1 == clubId) {
                return clubNames[clubId1] ?: clubId1
            }
        }
        return null
    }

    /**
     * Checks whether the user has to choose a club from the dropdown before switching to a role.
     *
     * @param picked The role the user pressed.
     * @param committeeClubs The clubs the user is committee of.
     * @return True for Committee when there is more than one club to choose from.
     */
    fun mustPickClub(picked: Role, committeeClubs: List<Membership>): Boolean {
        return picked == Role.COMMITTEE && committeeClubs.size > 1
    }

    /**
     * Gets the message to show for a switch that failed.
     *
     * @param error The reason from the switch, or null if none was given.
     * @return The reason, or SWITCH_FAILED when there is none.
     */
    fun switchMessage(error: String?): String {
        return error ?: SWITCH_FAILED
    }
}
