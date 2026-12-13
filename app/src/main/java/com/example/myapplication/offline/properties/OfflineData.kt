/*
 * What is saved on the phone for the offline pages.
 */
package com.example.myapplication.offline.properties

import com.example.myapplication.clubs.Membership
import com.example.myapplication.clubs.properties.Club
import com.example.myapplication.events.properties.Event
import com.example.myapplication.user.ProfileInfo

/**
 * The saved offline pages.
 *
 * @property profile The user's details, or null if they were never loaded.
 * @property events The events that have not ended: a student's own, or the committee's club's.
 * @property savedAt When it was saved, in milliseconds.
 * @property clubs Clubs by id: those of the events, the committee club and those the user is committee of.
 * @property committeeClubs The clubs the user is committee of, saved with the student pages for switching offline.
 */
data class OfflineData(
    val profile: ProfileInfo?,
    val events: List<Event>,
    val savedAt: Long,
    val clubs: Map<String, Club> = emptyMap(),
    val committeeClubs: List<Membership> = emptyList()
)
