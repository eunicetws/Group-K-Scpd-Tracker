package com.example.myapplication.clubs

import com.example.myapplication.clubs.properties.EventStat
import com.example.myapplication.clubs.properties.PeriodStats
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.events.properties.Participants
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Works out the numbers for the club Statistics page from the club's events and their sign-ups:
 * totals and averages for a month or a year, the best and worst event, and the activity types for the pie.
 * It does not use Firebase, so it can be unit tested.
 *
 * @property OTHER_TYPE Name shown in the pie for an event with no activity type.
 */
object ClubStatistics {

    const val OTHER_TYPE = "Other"

    /**
     * Makes one EventStat for each approved event that has ended.
     *
     * @param events The club's events.
     * @param signUps The sign-ups for those events.
     * @param memberUids Ids of the club's members, a participant in this set counts as a member.
     * @param now The current time in milliseconds.
     * @return One EventStat for each finished approved event.
     */
    fun buildEventStats(
        events: List<Event>,
        signUps: List<Participants>,
        memberUids: Set<String>,
        now: Long
    ): List<EventStat> {
        val stats = mutableListOf<EventStat>()
        for (event in events) {
            if (!EventRules.isPrevious(event, now)) {
                continue
            }
            var participants = 0
            var memberParticipants = 0
            for (signUp in signUps) {
                // Only those who signed in and signed out took part
                val uid = signUp.uid
                if (signUp.eventId == event.id && signUp.isComplete) {
                    participants += 1
                    if (memberUids.contains(uid)) {
                        memberParticipants += 1
                    }
                }
            }
            stats.add(EventStat(event, participants, memberParticipants))
        }
        return stats
    }

    /**
     * Keeps the events that started in one month.
     *
     * @param stats The events to look through.
     * @param year The year, for example 2026.
     * @param month The month, 1 for January to 12 for December.
     * @param zone Time zone used to work out the month an event started in.
     * @return The events that started in that month, soonest first.
     */
    fun inMonth(stats: List<EventStat>, year: Int, month: Int, zone: TimeZone = TimeZone.getDefault()): List<EventStat> {
        val result = mutableListOf<EventStat>()
        for (stat in stats) {
            val calendar = Calendar.getInstance(zone)
            calendar.timeInMillis = stat.event.startTime
            if (calendar.get(Calendar.YEAR) == year && calendar.get(Calendar.MONTH) + 1 == month) {
                result.add(stat)
            }
        }
        return result.sortedBy { stat -> stat.event.startTime }
    }

    /**
     * Keeps the events that started in one year.
     *
     * @param stats The events to look through.
     * @param year The year, for example 2026.
     * @param zone Time zone used to work out the year an event started in.
     * @return The events that started in that year, soonest first.
     */
    fun inYear(stats: List<EventStat>, year: Int, zone: TimeZone = TimeZone.getDefault()): List<EventStat> {
        val result = mutableListOf<EventStat>()
        for (stat in stats) {
            val calendar = Calendar.getInstance(zone)
            calendar.timeInMillis = stat.event.startTime
            if (calendar.get(Calendar.YEAR) == year) {
                result.add(stat)
            }
        }
        return result.sortedBy { stat -> stat.event.startTime }
    }

    /**
     * Works out a part as a percent of the whole.
     *
     * @param part The part.
     * @param whole The whole.
     * @return The percent rounded to a whole number, or 0 if there is no whole.
     */
    fun percent(part: Int, whole: Int): Int {
        if (whole <= 0) {
            return 0
        }
        return (part * 100.0 / whole).roundToInt()
    }

    /**
     * Adds up the totals, averages and percentages for the events of one month or one year.
     *
     * @param stats The events of one month or one year.
     * @return The numbers for those events. Best is the event with the most participants and worst the one
     * with the fewest, both null with no events. With no participants at all both percentages are 0.
     */
    fun summarize(stats: List<EventStat>): PeriodStats {
        if (stats.isEmpty()) {
            return PeriodStats(0, 0, 0.0, 0.0, 0, 0, null, null)
        }

        var totalParticipants = 0
        var totalMembers = 0
        var totalTarget = 0
        var best = stats[0]
        var worst = stats[0]
        for (stat in stats) {
            totalParticipants += stat.participants
            totalMembers += stat.memberParticipants
            totalTarget += stat.event.targetParticipants
            if (stat.participants > best.participants) {
                best = stat
            }
            if (stat.participants < worst.participants) {
                worst = stat
            }
        }

        val memberPercent = percent(totalMembers, totalParticipants)
        var nonMemberPercent = 0
        if (totalParticipants > 0) {
            nonMemberPercent = 100 - memberPercent
        }
        return PeriodStats(
            totalEvents = stats.size,
            totalParticipants = totalParticipants,
            averageParticipants = totalParticipants.toDouble() / stats.size,
            averageTarget = totalTarget.toDouble() / stats.size,
            memberPercent = memberPercent,
            nonMemberPercent = nonMemberPercent,
            best = best,
            worst = worst
        )
    }

    /**
     * Counts the participants for each activity type, for the pie chart.
     *
     * @param stats The events to count.
     * @return The number of participants for each activity type. An event with no activity type is counted as
     * Other, and types with no participants are left out.
     */
    fun participantsByActivityType(stats: List<EventStat>): Map<String, Int> {
        val totals = linkedMapOf<String, Int>()
        for ((event, participants) in stats) {
            var type = event.activityType.trim()
            if (type.isEmpty()) {
                type = OTHER_TYPE
            }
            var total = totals[type]
            if (total == null) {
                total = 0
            }
            totals[type] = total + participants
        }
        val result = linkedMapOf<String, Int>()
        for (type in totals.keys) {
            val total = totals[type]
            if (total != null && total > 0) {
                result[type] = total
            }
        }
        return result
    }

    /**
     * Writes an average with one decimal place, with no ".0" for a whole number.
     *
     * @param average The average.
     * @return The average as text, for example 12 or 12.5.
     */
    fun formatAverage(average: Double): String {
        val rounded = (average * 10.0).roundToInt() / 10.0
        if (rounded == floor(rounded)) {
            return rounded.toLong().toString()
        }
        return rounded.toString()
    }
}
