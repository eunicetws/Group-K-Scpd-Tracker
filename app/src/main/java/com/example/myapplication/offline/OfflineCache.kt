/*
 * What can still be seen without signal: the user's profile and the events that have not ended. It is saved as
 * encrypted JSON while online. It is only for showing, the server never trusts it.
 */
package com.example.myapplication.offline

import com.google.firebase.firestore.Source
import com.example.myapplication.attendance.properties.AttendanceRules
import com.example.myapplication.attendance.CodeStore
import com.example.myapplication.attendance.LocalStore
import com.example.myapplication.clubs.ClubManager
import com.example.myapplication.clubs.Membership
import com.example.myapplication.clubs.MembershipManager
import com.example.myapplication.clubs.MembershipRole
import com.example.myapplication.clubs.properties.Club
import com.example.myapplication.courses.CourseManager
import com.example.myapplication.courses.SchoolManager
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.ParticipantsManager
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.login.authentication.AuthManager
import com.example.myapplication.login.authentication.UserDetails
import com.example.myapplication.offline.properties.OfflineData
import com.example.myapplication.user.ProfileInfo
import com.example.myapplication.user.ProfileRules
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import org.json.JSONArray
import org.json.JSONObject

/**
 * Saves and reads the offline pages of each user, separately for student and for each committee club.
 */
object OfflineCache {

    private fun name(uid: String, clubId: String?) = LocalStore.OFFLINE + uid + "_" + (clubId ?: "student")

    /**
     * Keeps the events that have not ended, soonest first.
     *
     * @param events Any events.
     * @param now The time to check against, in milliseconds.
     * @return The ones still to come or running, without cancelled ones.
     */
    fun notEnded(events: List<Event>, now: Long): List<Event> {
        return events.filter { it.endTime > now && it.status != EventStatus.CANCELLED }.sortedBy { it.startTime }
    }

    /**
     * Keeps what the offline pages still show. A student's events go once they end. The committee's stay until
     * attendance closes, 24 hours after the end, so the code can still be shown.
     *
     * @param events Any events.
     * @param now The time to check against, in milliseconds.
     * @param clubId The committee club, or null for a student.
     * @return The events to keep.
     */
    private fun stillNeeded(events: List<Event>, now: Long, clubId: String?): List<Event> {
        val extra = if (clubId == null) 0L else AttendanceRules.CLOSE_AFTER_MILLIS
        return notEnded(events, now - extra)
    }

    /**
     * Loads the profile and events from Firebase and saves them. What can not be loaded keeps its saved value.
     *
     * @param uid Id of the user.
     * @param clubId The club the user is acting for as committee, or null for a student.
     */
    suspend fun refresh(uid: String, clubId: String?) {
        val saved = load(uid, clubId)
        val profile = loadProfile(uid) ?: saved?.profile
        val events = try {
            if (clubId == null) {
                val signUps = ParticipantsManager.getSignUps(uid)
                EventManager.getEventsByIds(signUps.map { it.eventId })
            } else {
                // Only the server's list replaces the saved one, without signal Firestore can answer with part of it
                EventManager.getClubEvents(clubId, Source.SERVER)
            }
        } catch (e: Exception) {
            print("Error: $e")
            saved?.events ?: return
        }
        val now = System.currentTimeMillis()
        val kept = stillNeeded(events, now, clubId)
        var committeeClubs = saved?.committeeClubs ?: emptyList()
        if (clubId == null) {
            try {
                committeeClubs = MembershipManager.getCommitteeClubs(uid)
            } catch (e: Exception) {
                print("Error: $e")
            }
        }
        val clubs = try {
            val wanted = kept.map { it.clubId } + committeeClubs.map { it.clubId } + listOfNotNull(clubId)
            ClubManager.getAllClubs().filterKeys { id -> id in wanted }
        } catch (e: Exception) {
            print("Error: $e")
            saved?.clubs ?: emptyMap()
        }
        save(uid, clubId, OfflineData(profile, kept, now, clubs, committeeClubs))

        // Committee: keep the codes of events that are on soon, to show them without signal
        if (clubId != null) {
            for (event in kept.filter { it.status == EventStatus.APPROVED }) {
                try {
                    CodeStore.download(event, now)
                } catch (e: Exception) {
                    print("Error: $e")
                }
            }
        }
    }

    private suspend fun loadProfile(uid: String): ProfileInfo? {
        val details: UserDetails = suspendCoroutine { continuation ->
            AuthManager.getUserDetails(uid) { details, _ -> continuation.resume(details) }
        } ?: return null
        var info = ProfileRules.profileInfo(details)
        try {
            var schoolId = details.schoolId
            val courseId = details.courseId
            if (courseId != null) {
                val course = CourseManager.getCourse(schoolID = schoolId, activeFilter = null)
                    .firstOrNull { it.courseID == courseId }
                if (course != null) {
                    info = info.copy(courseName = course.courseName)
                    schoolId = schoolId ?: course.schoolID
                }
            }
            val school = schoolId?.let { SchoolManager.getSchool(it) }
            if (school != null) {
                info = info.copy(schoolName = school.schoolName)
            }
        } catch (e: Exception) {
            print("Error: $e")
        }
        return info
    }

    private fun save(uid: String, clubId: String?, data: OfflineData) {
        val json = JSONObject().put("savedAt", data.savedAt)
        val profile = data.profile
        if (profile != null) {
            json.put(
                "profile",
                JSONObject()
                    .put("name", profile.name)
                    .put("studentID", profile.studentID)
                    .put("libraryNumber", profile.libraryNumber)
                    .put("courseName", profile.courseName)
                    .put("year", profile.year)
                    .put("scpdPoints", profile.scpdPoints)
                    .put("totalEvents", profile.totalEvents)
                    .put("schoolName", profile.schoolName)
            )
        }
        json.put("events", JSONArray(data.events.map { event ->
            JSONObject()
                .put("id", event.id)
                .put("clubId", event.clubId)
                .put("title", event.title)
                .put("venue", event.venue)
                .put("startTime", event.startTime)
                .put("endTime", event.endTime)
                .put("status", event.status.name)
                .put("pointsRequested", event.pointsRequested)
                .put("capacity", event.capacity)
                .put("bookedCount", event.bookedCount)
        }))
        val clubs = JSONObject()
        for ((id, club) in data.clubs) {
            clubs.put(
                id,
                JSONObject()
                    .put("name", club.name)
                    .put("description", club.description)
                    .put("logoUrl", club.logoUrl)
                    .put("category", club.category)
            )
        }
        json.put("clubs", clubs)
        json.put("committeeClubs", JSONArray(data.committeeClubs.map { membership ->
            JSONObject()
                .put("clubId", membership.clubId)
                .put("role", membership.role.name)
                .put("position", membership.position)
                .put("isPresident", membership.isPresident)
        }))
        LocalStore.save(name(uid, clubId), json.toString())
    }

    /**
     * Reads the saved offline pages, without the events that have ended since they were saved.
     *
     * @param uid Id of the user.
     * @param clubId The committee club, or null for a student.
     * @return The saved data, or null if there is none.
     */
    fun load(uid: String, clubId: String?): OfflineData? {
        val text = LocalStore.load(name(uid, clubId)) ?: return null
        return try {
            val json = JSONObject(text)
            val profile = json.optJSONObject("profile")?.let {
                ProfileInfo(
                    name = it.getString("name"),
                    studentID = it.getString("studentID"),
                    libraryNumber = it.getString("libraryNumber"),
                    courseName = it.getString("courseName"),
                    year = it.getString("year"),
                    scpdPoints = it.getLong("scpdPoints"),
                    totalEvents = it.getLong("totalEvents"),
                    schoolName = it.getString("schoolName")
                )
            }
            val array = json.getJSONArray("events")
            val events = List(array.length()) { index ->
                val event = array.getJSONObject(index)
                Event(
                    id = event.getString("id"),
                    clubId = event.getString("clubId"),
                    title = event.getString("title"),
                    venue = event.getString("venue"),
                    startTime = event.getLong("startTime"),
                    endTime = event.getLong("endTime"),
                    status = EventStatus.valueOf(event.getString("status")),
                    pointsRequested = event.optInt("pointsRequested"),
                    capacity = event.optInt("capacity"),
                    bookedCount = event.optInt("bookedCount")
                )
            }
            val clubs = mutableMapOf<String, Club>()
            val saved = json.optJSONObject("clubs")
            if (saved != null) {
                for (id in saved.keys()) {
                    val club = saved.optJSONObject(id)
                    // An earlier save kept only the name
                    clubs[id] = if (club == null) {
                        Club(id = id, name = saved.getString(id))
                    } else {
                        Club(
                            id = id,
                            name = club.getString("name"),
                            description = club.getString("description"),
                            logoUrl = club.getString("logoUrl"),
                            category = club.getString("category")
                        )
                    }
                }
            }
            val committeeClubs = json.optJSONArray("committeeClubs")?.let { list ->
                List(list.length()) { index ->
                    val membership = list.getJSONObject(index)
                    Membership(
                        uid = uid,
                        clubId = membership.getString("clubId"),
                        role = MembershipRole.valueOf(membership.getString("role")),
                        position = membership.getString("position"),
                        isPresident = membership.getBoolean("isPresident")
                    )
                }
            } ?: emptyList()
            val kept = stillNeeded(events, System.currentTimeMillis(), clubId)
            OfflineData(profile, kept, json.getLong("savedAt"), clubs, committeeClubs)
        } catch (e: Exception) {
            print("Error: $e")
            null
        }
    }
}
