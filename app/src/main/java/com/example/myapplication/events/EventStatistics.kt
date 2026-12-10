package com.example.myapplication.events

import com.example.myapplication.events.properties.EventStats
import com.example.myapplication.events.properties.SignUps
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt
/**
 * Works out the numbers for the Event Statistics page from the people who signed up for an event.
 *
 * @property OTHER_SCHOOL Name shown in the pie for someone whose school is not known.
 */
object EventStatistics {

    const val OTHER_SCHOOL = "Other"

    /**
     * Works out a part as a percent of a whole.
     *
     * @param part The part.
     * @param whole The whole.
     * @return The percent rounded to a whole number, or 0 if the whole is 0 or less.
     */
    fun percent(part: Int, whole: Int): Int {
        if (whole <= 0) {
            return 0
        }
        return (part * 100.0 / whole).roundToInt()
    }

    /**
     * Works out every number of the Event Statistics page.
     *
     * The participants are the sign-ups who are marked as attended.
     *
     * @param signUps Everyone who signed up for the event.
     * @param targetParticipants How many participants the event aimed for.
     * @param zone Time zone used when working out the average check in and out times.
     * @return The numbers for the page.
     */
    fun summarize(signUps: List<SignUps>, targetParticipants: Int, zone: TimeZone = TimeZone.getDefault()): EventStats {
        val participants = ParticipationManager.participants(signUps)

        val signUpMembers = countMembers(signUps)
        val participantMembers = countMembers(participants)

        val checkIns = mutableListOf<Long>()
        val checkOuts = mutableListOf<Long>()
        for ((_, _, _, _, _, _, checkIn, checkOut) in participants) {
            if (checkIn != null) {
                checkIns.add(checkIn)
            }
            if (checkOut != null) {
                checkOuts.add(checkOut)
            }
        }

        return EventStats(
            signUps = signUps.size,
            memberSignUpPercent = percent(signUpMembers, signUps.size),
            nonMemberSignUpPercent = nonMemberPercent(signUpMembers, signUps.size),
            signUpsBySchool = bySchool(signUps),
            participants = participants.size,
            targetParticipants = targetParticipants,
            memberParticipantPercent = percent(participantMembers, participants.size),
            nonMemberParticipantPercent = nonMemberPercent(participantMembers, participants.size),
            participantsBySchool = bySchool(participants),
            signUpsParticipatedPercent = percent(participants.size, signUps.size),
            targetReachedPercent = percent(participants.size, targetParticipants),
            averageCheckIn = averageTime(checkIns, zone),
            averageCheckOut = averageTime(checkOuts, zone)
        )
    }

    /**
     * Counts how many of the people are in the club.
     *
     * @param people The people to count.
     * @return The number of people who are a member or committee of the club.
     */
    private fun countMembers(people: List<SignUps>): Int {
        var count = 0
        for ((_, _, _, _, isClubMember) in people) {
            if (isClubMember) {
                count += 1
            }
        }
        return count
    }

    /**
     * Works out the percent of people who are not in the club.
     *
     * @param members How many of the people are in the club.
     * @param total How many people there are.
     * @return The rest of 100 after the members, or 0 if there is nobody.
     */
    private fun nonMemberPercent(members: Int, total: Int): Int {
        if (total <= 0) {
            return 0
        }
        return 100 - percent(members, total)
    }

    /**
     * Counts how many people there are for each school, for a pie.
     *
     * @param people The people to count.
     * @return The number of people for each school. A person with no school is counted as Others.
     */
    fun bySchool(people: List<SignUps>): Map<String, Int> {
        val totals = linkedMapOf<String, Int>()
        for ((_, _, _, school1) in people) {
            var school = school1.trim()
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
     * Works out the average of the times of the day.
     *
     * @param times Times in milliseconds.
     * @param zone Time zone used to read the time of day.
     * @return The average as hours and minutes like 20:10, or a dash if there are no times.
     */
    fun averageTime(times: List<Long>, zone: TimeZone = TimeZone.getDefault()): String {
        if (times.isEmpty()) {
            return "-"
        }
        var totalMinutes = 0L
        for (time in times) {
            val calendar = Calendar.getInstance(zone)
            calendar.timeInMillis = time
            totalMinutes += calendar.get(Calendar.HOUR_OF_DAY) * 60L + calendar.get(Calendar.MINUTE)
        }
        val average = (totalMinutes.toDouble() / times.size).roundToInt()
        val hours = average / 60
        val minutes = average % 60
        return "${ EventForm.isTwoDigit(hours) }:${ EventForm.isTwoDigit(minutes) }"
    }
}
