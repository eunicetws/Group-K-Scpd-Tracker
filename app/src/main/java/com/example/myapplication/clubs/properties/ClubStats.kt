package com.example.myapplication.clubs.properties

import com.example.myapplication.events.properties.Event

/**
 * One of the club's finished events with how many people signed up for it, made by
 * ClubStatistics.buildEventStats. Used for the bar chart, the pie and the totals of a month or a year.
 *
 * @property event The event.
 * @property participants How many people signed up for it.
 * @property memberParticipants How many of them are members of the club.
 */
data class EventStat(
    val event: Event,
    val participants: Int,
    val memberParticipants: Int
)

/**
 * The numbers shown on the club Statistics page for one month or one year, made by ClubStatistics.summarize.
 *
 * @property totalEvents How many events finished in the period.
 * @property totalParticipants How many people signed up across those events.
 * @property averageParticipants Participants per event.
 * @property averageTarget Target participants per event.
 * @property memberPercent Percent of the participants who are members of the club.
 * @property nonMemberPercent Percent who are not members. With memberPercent it adds up to 100, or both are
 * 0 when nobody signed up.
 * @property best The event with the most participants, or null when there are no events.
 * @property worst The event with the fewest participants, or null when there are no events.
 */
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
