package com.example.myapplication.ui.clubs

import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.events.properties.Participants
import java.util.Calendar
import java.util.TimeZone

// One event with the people who signed up for it, for the statistics page
data class EventStat(
    val event: Event,
    val participants: Int,
    val memberParticipants: Int
)

// The numbers shown for a month or a year
data class PeriodStats(
    val totalEvents: Int,
    val totalParticipants: Int,
    val averageParticipants: Double,
    val averageTarget: Double,
    val memberPercent: Int,
    val nonMemberPercent: Int,
    val best: EventStat?,
    val worst: EventStat?
)

object ClubStatistics {

    // Shown in the pie for an event with no activity type
    const val OTHER_TYPE = "Other"

    /**
     * Params: events (the club's events), participations (their sign-ups), memberUids (the club's members), now
     *
     * One EventStat for each approved event that has ended. Everyone who has a sign-up in the participations
     * for the event is counted, whether or not their attendance was marked, because attendance is not taken
     * in the app yet. A participant who is in memberUids counts as a member. Events that are pending, denied,
     * cancelled or not over yet are left out because they have no result.
     */
    fun buildEventStats(
        events: List<Event>,
        participations: List<Participants>,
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
            for (participation in participations) {
                if (participation.eventId == event.id) {
                    participants += 1
                    if (memberUids.contains(participation.uid)) {
                        memberParticipants += 1
                    }
                }
            }
            stats.add(EventStat(event, participants, memberParticipants))
        }
        return stats
    }

    /**
     * Params: stats, year, month (1 to 12), zone
     *
     * The events that started in that month, soonest first.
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
     * Params: stats, year, zone
     *
     * The events that started in that year, soonest first.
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
     * Params: stats (the events of one month or one year)
     *
     * The totals, averages and percentages for those events. Best is the event with the most participants
     * and worst the one with the fewest, both null with no events. With no participants at all both
     * percentages are 0.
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
     * Params: stats
     *
     * The number of participants for each activity type, for the pie chart. An event with no activity
     * type is counted as Other. Types with no participants are left out.
     */
    fun participantsByActivityType(stats: List<EventStat>): Map<String, Int> {
        val totals = linkedMapOf<String, Int>()
        for (stat in stats) {
            var type = stat.event.activityType.trim()
            if (type.isEmpty()) {
                type = OTHER_TYPE
            }
            var total = totals[type]
            if (total == null) {
                total = 0
            }
            totals[type] = total + stat.participants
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
     * Params: average
     *
     * An average with one decimal place, with no ".0" for a whole number, for example 12 or 12.5.
     */
    fun formatAverage(average: Double): String {
        val rounded = Math.round(average * 10.0) / 10.0
        if (rounded == Math.floor(rounded)) {
            return rounded.toLong().toString()
        }
        return rounded.toString()
    }
}
