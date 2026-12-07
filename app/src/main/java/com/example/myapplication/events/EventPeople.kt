package com.example.myapplication.events

import com.example.myapplication.memberships.ClubPeopleManager
import com.example.myapplication.memberships.MembershipManager
import com.example.myapplication.memberships.MembershipRole
import com.example.myapplication.participations.ParticipationManager
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

// One person who signed up for an event, with what is known about them
data class EventPerson(
    val uid: String,
    val name: String,
    val studentId: String,
    // The school code of the person, for example MCOMP, blank if not known
    val school: String,
    // True if they are a member or committee of the club that holds the event
    val isClubMember: Boolean,
    // True once they are marked as a participant of the event
    val attended: Boolean,
    // When they checked in and out, in milliseconds, null if not saved
    val checkIn: Long?,
    val checkOut: Long?
)

object EventPeopleRules {

    private const val TIME_FORMAT = "dd/MM/yy HH:mm"

    /**
     * Params: people
     *
     * The people marked as participants of the event, in the order they were given.
     */
    fun participants(people: List<EventPerson>): List<EventPerson> {
        val result = mutableListOf<EventPerson>()
        for (person in people) {
            if (person.attended) {
                result.add(person)
            }
        }
        return result
    }

    /**
     * Params: people, query
     *
     * The people whose name or student ID contains the search text, ignoring capital letters.
     * Empty text keeps everyone.
     */
    fun search(people: List<EventPerson>, query: String): List<EventPerson> {
        val text = query.trim()
        if (text.isEmpty()) {
            return people
        }
        val result = mutableListOf<EventPerson>()
        for (person in people) {
            if (person.name.contains(text, ignoreCase = true) || person.studentId.contains(text, ignoreCase = true)) {
                result.add(person)
            }
        }
        return result
    }

    /**
     * Params: people
     *
     * The people sorted by name, ignoring capital letters.
     */
    fun sortedByName(people: List<EventPerson>): List<EventPerson> {
        return people.sortedBy { person -> person.name.lowercase() }
    }

    /**
     * Params: millis (null if no time), zone
     *
     * A check in or out time for the table, for example 24/10/26 10:30, or a dash if there is none.
     */
    fun formatTime(millis: Long?, zone: TimeZone = TimeZone.getDefault()): String {
        if (millis == null) {
            return "-"
        }
        val format = SimpleDateFormat(TIME_FORMAT, Locale.US)
        format.timeZone = zone
        return format.format(Date(millis))
    }

    /**
     * Params: millis (null if no time), zone
     *
     * A time as it is typed in the edit box, for example 2026-10-24 10:30, or nothing if there is none.
     */
    fun formatForInput(millis: Long?, zone: TimeZone = TimeZone.getDefault()): String {
        if (millis == null) {
            return ""
        }
        val format = SimpleDateFormat(EventForm.DATE_FORMAT, Locale.US)
        format.timeZone = zone
        return format.format(Date(millis))
    }

    /**
     * Params: checkInText, checkOutText (what was typed, blank for none), zone
     *
     * Reads the typed check in and out times. Returns the two times (null for a blank one) and no message,
     * or no times and the message to show. A time must be like 2026-10-24 10:30, and the check out can not
     * be before the check in.
     */
    fun readTimes(
        checkInText: String,
        checkOutText: String,
        zone: TimeZone = TimeZone.getDefault()
    ): Triple<Long?, Long?, String?> {
        var checkIn: Long? = null
        if (checkInText.isNotBlank()) {
            checkIn = EventForm.toFormattedDate(checkInText, zone)
            if (checkIn == null) {
                return Triple(null, null, "Check in must look like 2026-10-24 10:30")
            }
        }
        var checkOut: Long? = null
        if (checkOutText.isNotBlank()) {
            checkOut = EventForm.toFormattedDate(checkOutText, zone)
            if (checkOut == null) {
                return Triple(null, null, "Check out must look like 2026-10-24 10:30")
            }
        }
        if (checkIn != null && checkOut != null && checkOut < checkIn) {
            return Triple(null, null, "Check out can not be before check in")
        }
        return Triple(checkIn, checkOut, null)
    }
}

object EventPeopleManager {

    private const val USERS = "users"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    /**
     * Params: eventId, clubId (the club that holds the event), result
     *
     * Loads everyone who signed up for the event, from the participations collection. Each person's name,
     * student ID and school are read from their user, found by the user id in the participation. Whether they
     * are in the club is read from the club's memberships.
     */
    fun loadPeople(eventId: String, clubId: String, result: (List<EventPerson>, String?) -> Unit) {
        ParticipationManager.getParticipationsForEvents(listOf(eventId)) { participations, participationsError ->
            MembershipManager.getClubMembers(clubId) { memberships, _ ->
                val clubUids = mutableSetOf<String>()
                for ((uid, _, role) in memberships) {
                    if (role == MembershipRole.MEMBER || role == MembershipRole.COMMITTEE) {
                        clubUids.add(uid)
                    }
                }

                if (participations.isEmpty()) {
                    result(emptyList(), participationsError)
                    return@getClubMembers
                }

                // One read for each person, so a user that can not be read only leaves a dash
                val names = mutableMapOf<String, String>()
                val studentIds = mutableMapOf<String, String>()
                val schools = mutableMapOf<String, String>()
                var finished = 0
                var failed = 0
                var userError: String? = null

                val finish = {
                    finished += 1
                    if (finished == participations.size) {
                        val people = mutableListOf<EventPerson>()
                        for ((uid, _, _, attended, checkIn1, checkOut1) in participations) {
                            var name = names[uid]
                            if (name == null) {
                                name = "-"
                            }
                            var studentId = studentIds[uid]
                            if (studentId == null) {
                                studentId = "-"
                            }
                            var school = schools[uid]
                            if (school == null) {
                                school = ""
                            }
                            var checkIn: Long? = null
                            if (checkIn1 != null) {
                                checkIn = checkIn1.time
                            }
                            var checkOut: Long? = null
                            if (checkOut1 != null) {
                                checkOut = checkOut1.time
                            }
                            people.add(
                                EventPerson(
                                    uid = uid,
                                    name = name,
                                    studentId = studentId,
                                    school = school,
                                    isClubMember = clubUids.contains(uid),
                                    attended = attended,
                                    checkIn = checkIn,
                                    checkOut = checkOut
                                )
                            )
                        }

                        var error = participationsError
                        if (error == null && failed == participations.size) {
                            error = userError
                        }
                        result(EventPeopleRules.sortedByName(people), error)
                    }
                }

                for (participation in participations) {
                    val uid = participation.uid
                    db.collection(USERS).document(uid)
                        .get()
                        .addOnSuccessListener { doc ->
                            val name = doc.getString("name")
                            if (name != null) {
                                names[uid] = name
                            }
                            val studentId = doc.get("student_id")
                            if (studentId != null) {
                                studentIds[uid] = studentId.toString()
                            }
                            val school = doc.getString("school")
                            if (school != null) {
                                schools[uid] = school
                            }
                            finish()
                        }
                        .addOnFailureListener { e ->
                            print("Error: $e")
                            userError = e.message
                            failed += 1
                            finish()
                        }
                }
            }
        }
    }

    /**
     * Params: eventId, studentId, people (everyone now on the event), checkIn (milliseconds), result
     *
     * Marks the student with this ID as a participant who checked in at that time. They do not need to have
     * signed up. Says so if there is no such student or they are already a participant.
     */
    fun addParticipantByStudentId(
        eventId: String,
        studentId: String,
        people: List<EventPerson>,
        checkIn: Long,
        result: (Boolean, String?) -> Unit
    ) {
        if (studentId.trim().isEmpty()) {
            result(false, "Enter a student ID")
            return
        }

        ClubPeopleManager.findUserByStudentId(studentId) { uid, findError ->
            if (uid == null) {
                result(false, findError)
                return@findUserByStudentId
            }
            var alreadyParticipant = false
            for (person in people) {
                if (person.uid == uid && person.attended) {
                    alreadyParticipant = true
                }
            }
            if (alreadyParticipant) {
                result(false, "This student is already a participant")
            } else {
                ParticipationManager.saveAttendance(eventId, uid, checkIn, null, result)
            }
        }
    }
}
