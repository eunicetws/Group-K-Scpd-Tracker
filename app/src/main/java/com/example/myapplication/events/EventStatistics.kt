package com.example.myapplication.events

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

// The numbers on the Event Statistics page
data class EventStats(
    val signUps: Int,
    val memberSignUpPercent: Int,
    val nonMemberSignUpPercent: Int,
    // Sign-ups of each school, for the first pie
    val signUpsBySchool: Map<String, Int>,
    val participants: Int,
    val targetParticipants: Int,
    val memberParticipantPercent: Int,
    val nonMemberParticipantPercent: Int,
    // Participants of each school, for the second pie
    val participantsBySchool: Map<String, Int>,
    // Participants as a percent of the sign-ups
    val signUpsParticipatedPercent: Int,
    // Participants as a percent of the target participants
    val targetReachedPercent: Int,
    val averageCheckIn: String,
    val averageCheckOut: String
)

object EventStatistics {

    // Shown in the pie for someone whose school is not known
    const val OTHER_SCHOOL = "Other"

    /**
     * Params: part, whole
     *
     * part as a whole-number percent of whole. 0 if there is no whole.
     */
    fun percent(part: Int, whole: Int): Int {
        if (whole <= 0) {
            return 0
        }
        return Math.round(part * 100.0 / whole).toInt()
    }

    /**
     * Params: people (everyone who signed up or took part in the event), targetParticipants, zone
     *
     * The event's numbers. Sign-ups are everyone on the event. Participants are the people marked as
     * having taken part. Members are people in the club that holds the event. With nobody in a group
     * both of its percentages are 0.
     */
    fun summarize(people: List<EventPerson>, targetParticipants: Int, zone: TimeZone = TimeZone.getDefault()): EventStats {
        val participants = EventPeopleRules.participants(people)

        val signUpMembers = countMembers(people)
        val participantMembers = countMembers(participants)

        val checkIns = mutableListOf<Long>()
        val checkOuts = mutableListOf<Long>()
        for (person in participants) {
            if (person.checkIn != null) {
                checkIns.add(person.checkIn)
            }
            if (person.checkOut != null) {
                checkOuts.add(person.checkOut)
            }
        }

        return EventStats(
            signUps = people.size,
            memberSignUpPercent = percent(signUpMembers, people.size),
            nonMemberSignUpPercent = nonMemberPercent(signUpMembers, people.size),
            signUpsBySchool = bySchool(people),
            participants = participants.size,
            targetParticipants = targetParticipants,
            memberParticipantPercent = percent(participantMembers, participants.size),
            nonMemberParticipantPercent = nonMemberPercent(participantMembers, participants.size),
            participantsBySchool = bySchool(participants),
            signUpsParticipatedPercent = percent(participants.size, people.size),
            targetReachedPercent = percent(participants.size, targetParticipants),
            averageCheckIn = averageTimeOfDay(checkIns, zone),
            averageCheckOut = averageTimeOfDay(checkOuts, zone)
        )
    }

    // How many of the people are in the club
    private fun countMembers(people: List<EventPerson>): Int {
        var count = 0
        for (person in people) {
            if (person.isClubMember) {
                count += 1
            }
        }
        return count
    }

    // The rest of 100 after the members, or 0 if there is nobody
    private fun nonMemberPercent(members: Int, total: Int): Int {
        if (total <= 0) {
            return 0
        }
        return 100 - percent(members, total)
    }

    /**
     * Params: people
     *
     * How many people there are for each school, for a pie. A person with no school is counted as Other.
     */
    fun bySchool(people: List<EventPerson>): Map<String, Int> {
        val totals = linkedMapOf<String, Int>()
        for (person in people) {
            var school = person.school.trim()
            if (school.isEmpty()) {
                school = OTHER_SCHOOL
            }
            var total = totals[school]
            if (total == null) {
                total = 0
            }
            totals[school] = total + 1
        }
        return totals
    }

    /**
     * Params: times (milliseconds), zone
     *
     * The average of the times of the day, as hours and minutes like 20:10, ignoring which day each is
     * on. A dash if there are no times.
     */
    fun averageTimeOfDay(times: List<Long>, zone: TimeZone = TimeZone.getDefault()): String {
        if (times.isEmpty()) {
            return "-"
        }
        var totalMinutes = 0L
        for (time in times) {
            val calendar = Calendar.getInstance(zone)
            calendar.timeInMillis = time
            totalMinutes += calendar.get(Calendar.HOUR_OF_DAY) * 60L + calendar.get(Calendar.MINUTE)
        }
        val average = (totalMinutes.toDouble() / times.size).roundToInt().toInt()
        val hours = average / 60
        val minutes = average % 60
        return EventForm.isTwoDigit(hours) + ":" + EventForm.isTwoDigit(minutes)
    }
}
