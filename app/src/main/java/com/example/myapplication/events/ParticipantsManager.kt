package com.example.myapplication.events

import com.example.myapplication.events.properties.withSessionDates
import com.example.myapplication.events.properties.Event
import com.example.myapplication.courses.CourseManager
import com.example.myapplication.Filter
import com.example.myapplication.events.properties.SignUps
import com.example.myapplication.events.properties.Participants
import com.example.myapplication.Format
import com.example.myapplication.clubs.MemberManager
import com.example.myapplication.clubs.Membership
import com.example.myapplication.clubs.MembershipManager
import com.example.myapplication.clubs.MembershipRole
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.TimeZone
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import com.example.myapplication.events.properties.EventClash
import com.example.myapplication.events.properties.EventStatus

/**
 * Reads and writes the participants collection, which holds who signed up for and attended each event.
 */
object ParticipantsManager {

    private const val PARTICIPANTS = "participants"
    private const val USERS = "users"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    /**
     * Listens to the events a user signed up for, so the calendar updates when they sign up or leave.
     *
     * @param uid id of the user.
     * @param onChange Gets the ids of the events, each once, and an error message or null.
     * @return A function that stops listening, call it when the page is closed.
     */
    fun listenToSignUpEventIds(uid: String, onChange: (List<String>, String?) -> Unit): () -> Unit {
        val listener = db.collection(PARTICIPANTS)
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    print("Error: $e")
                    onChange(emptyList(), e.message)
                    return@addSnapshotListener
                }
                val eventIds = mutableListOf<String>()
                if (snapshot != null) {
                    for (doc in snapshot.documents) {
                        // The event id is a field, and also the part of the document id before the underscore
                        var eventId = doc.getString("eventId")
                        if (eventId == null) {
                            eventId = doc.id.substringBefore("_")
                        }
                        if (!eventIds.contains(eventId)) {
                            eventIds.add(eventId)
                        }
                    }
                }
                onChange(eventIds, null)
            }
        return { listener.remove() }
    }

    /**
     * Makes the document id of a sign-up, one per user per event.
     *
     * @param eventId id of the event.
     * @param uid id of the user.
     * @return The event id, an underscore and the user id.
     */
    fun participationId(eventId: String, uid: String): String {
        return eventId + "_" + uid
    }

    /**
     * Counts the participants of the event: the people with both a sign in and a sign out.
     *
     * @param eventId id of the event.
     * @return How many people attended.
     * @throws Exception If the Firestore query fails.
     */
    suspend fun countAttended(eventId: String): Int {
        val snapshot = db.collection(PARTICIPANTS)
            .whereEqualTo("eventId", eventId)
            .whereEqualTo("attended", true)
            .get()
            .await()
        return snapshot.documents.count { it.get("checkIn") != null && it.get("checkOut") != null }
    }

    /**
     * Reads the event id and the user id out of an id made by participationId.
     *
     * Some sign-ups were saved without the eventId or uid field, so the id is the one thing they always have.
     *
     * @param documentId A participation document id {event id}_{user id}.
     * @return The event id and the user id, or null if the id is not in that form.
     */
    fun idsFromDocumentId(documentId: String): Pair<String, String>? {
        val separator = documentId.indexOf("_")
        if (separator <= 0 || separator == documentId.length - 1) {
            return null
        }
        return Pair(documentId.substring(0, separator), documentId.substring(separator + 1))
    }

    /**
     * Loads every sign-up for these events, whether the person attended or not.
     *
     * Each event is asked for by the start of the document id, so a sign-up is found even if it was saved without an eventId field.
     *
     * @param eventIds Ids of the events to load.
     * @return The sign-ups of all the events.
     * @throws Exception If a Firestore query fails.
     */
    suspend fun getEventParticipants(eventIds: List<String>): List<Participants> {
        val participants = mutableListOf<Participants>()

        for (eventId in eventIds) {
            // First try the eventId field
            var snapshot = db.collection(PARTICIPANTS)
                .whereEqualTo("eventId", eventId)
                .get()
                .await()

            // If none have the field, use the document id, which starts with the event id
            if (snapshot.isEmpty) {
                val prefix = eventId + "_"
                snapshot = db.collection(PARTICIPANTS)
                    .orderBy(FieldPath.documentId())
                    .startAt(prefix)
                    .endAt(prefix + "\uf8ff")
                    .get()
                    .await()
            }

            // save all participant to return
            for (doc in snapshot.documents) {
                val participant = toParticipants(doc)
                if (participant != null) {
                    participants.add(participant)
                }
            }
        }

        return participants
    }

    /**
     * Checks whether the user has signed up for the event.
     *
     * @param eventId id of the event.
     * @param uid id of the user.
     * @return True if the user has signed up, otherwise false.
     * @throws Exception If the Firestore request fails.
     */
    suspend fun isSignedUp(eventId: String, uid: String): Boolean {
        val doc = db.collection(PARTICIPANTS)
            .document(participationId(eventId, uid))
            .get()
            .await()
        return doc.exists()
    }

    /**
     * Loads every event the user signed up for, attended or not.
     *
     * @param uid id of the user.
     * @return The user's sign-ups.
     * @throws Exception If the Firestore query fails.
     */
    suspend fun getSignUps(uid: String): List<Participants> {
        val snapshot = db.collection(PARTICIPANTS)
            .whereEqualTo("uid", uid)
            .get()
            .await()

        val signUps = mutableListOf<Participants>()
        for (doc in snapshot.documents) {
            val signUp = toParticipants(doc)
            if (signUp != null) {
                signUps.add(signUp)
            }
        }
        return signUps
    }

    /**
     * Signs the user up by adding their participation row and 1 to the event's bookedCount together, so the event
     * can never go over its capacity.
     *
     * @param eventId id of the event.
     * @param uid id of the user.
     * @throws IllegalStateException If the event is not found, is full or has ended, or the user already signed up.
     * @throws Exception If the Firestore transaction fails.
     */
    suspend fun signUp(eventId: String, uid: String) {
        // Stop a student booking two events that overlap in time. Cancelled and rejected events do not count.
        val wanted = EventManager.getEventsByIds(listOf(eventId)).firstOrNull()
        if (wanted != null) {
            val otherIds = getSignUps(uid).map { it.eventId }.filter { it != eventId }
            val booked = EventManager.getEventsByIds(otherIds).filter { it.status == EventStatus.APPROVED }
            val clash = EventClash.findClash(wanted, booked)
            if (clash != null) {
                throw IllegalStateException("This event clashes with \"" + clash.title + "\", which you already signed up for")
            }
        }

        val eventRef = db.collection("events").document(eventId)
        val participationRef = db.collection(PARTICIPANTS).document(participationId(eventId, uid))

        // transaction is a Firestore function that groups several reads and writes so they either succeed or all fail together.
        // In signUp, it makes sure the sign-up row and the event's bookedCount change together, so two people can't take the last spot at once.
        db.runTransaction { transaction ->
            // Read the event and any sign-up already saved
            val event = transaction.get(eventRef)
            val existing = transaction.get(participationRef)
            if (!event.exists()) {
                throw IllegalStateException("Event not found")
            }
            if (existing.exists()) {
                throw IllegalStateException("You have already signed up")
            }

            // Stop if the event is full or has ended
            var booked = 0L
            val bookedValue = event.getLong("bookedCount")
            if (bookedValue != null) {
                booked = bookedValue
            }
            var capacity = 0L
            val capacityValue = event.getLong("capacity")
            if (capacityValue != null) {
                capacity = capacityValue
            }
            if (capacity in 1..booked) {
                throw IllegalStateException("This event is full")
            }
            val endTime = event.toObject(Event::class.java)?.withSessionDates()?.endTime
            if (endTime != null && endTime > 0L && endTime <= System.currentTimeMillis()) {
                throw IllegalStateException("This event has ended")
            }

            // Save the sign-up and count it
            val data = hashMapOf(
                "uid" to uid,
                "eventId" to eventId,
                "registeredAt" to FieldValue.serverTimestamp(),
                "attended" to false
            )
            transaction.set(participationRef, data)
            transaction.update(eventRef, "bookedCount", booked + 1)
            null
        }.await()
    }

    /**
     * Cancels the user's sign-up by removing their participation row and 1 from the event's bookedCount together.
     *
     * It cannot cancel once the attendance is signed, and it fails if the user has not signed up.
     *
     * @param eventId id of the event.
     * @param uid id of the user.
     * @param result Called with true if the cancel worked, otherwise false and the error message.
     */
    fun cancel(eventId: String, uid: String, result: (Boolean, String?) -> Unit) {
        val eventRef = db.collection("events").document(eventId)
        val participationRef = db.collection(PARTICIPANTS).document(participationId(eventId, uid))

        db.runTransaction { transaction ->
            // Read the event and the sign-up
            val event = transaction.get(eventRef)
            val existing = transaction.get(participationRef)
            if (!existing.exists()) {
                throw IllegalStateException("You have not signed up")
            }
            if (existing.getBoolean("attended") == true) {
                throw IllegalStateException("Your attendance is already signed")
            }

            // Remove the sign-up and the count
            var booked = 0L
            val bookedValue = event.getLong("bookedCount")
            if (bookedValue != null) {
                booked = bookedValue
            }
            transaction.delete(participationRef)
            if (event.exists() && booked > 0) {
                transaction.update(eventRef, "bookedCount", booked - 1)
            }
            null
        }
            .addOnSuccessListener { result(true, null) }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(false, e.message)
            }
    }

    /**
     * Takes a person off an event's sign-ups, for the club's committee.
     *
     * It removes their participation row and 1 from the event's bookedCount together. Unlike cancel, it works
     * even if their attendance was marked.
     *
     * @param eventId id of the event.
     * @param uid id of the person to remove.
     * @param result Called with true if the removal worked, otherwise false and the error message.
     */
    fun removeSignUp(eventId: String, uid: String, result: (Boolean, String?) -> Unit) {
        val eventRef = db.collection("events").document(eventId)
        val participationRef = db.collection(PARTICIPANTS).document(participationId(eventId, uid))

        db.runTransaction { transaction ->
            val event = transaction.get(eventRef)
            val existing = transaction.get(participationRef)
            if (!existing.exists()) {
                throw IllegalStateException("This person has not signed up")
            }

            var booked = 0L
            val bookedValue = event.getLong("bookedCount")
            if (bookedValue != null) {
                booked = bookedValue
            }
            transaction.delete(participationRef)
            if (event.exists() && booked > 0) {
                transaction.update(eventRef, "bookedCount", booked - 1)
            }
            null
        }
            .addOnSuccessListener { result(true, null) }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(false, e.message)
            }
    }

    /**
     * Marks a person as a participant of the event, with the times they checked in and out.
     *
     * If they had signed up, their row is updated. If not, a row is made for them and they are added to the event's
     * sign-up count, even if it is full, because they are there. A time of null takes that time away.
     *
     * @param eventId id of the event.
     * @param uid id of the person.
     * @param checkIn Check in time in milliseconds, or null for none.
     * @param checkOut Check out time in milliseconds, or null for none.
     * @param result Called with true if the save worked, otherwise false and the error message.
     */
    fun saveAttendance(
        eventId: String,
        uid: String,
        checkIn: Long?,
        checkOut: Long?,
        result: (Boolean, String?) -> Unit
    ) {
        val participationRef = db.collection(PARTICIPANTS).document(participationId(eventId, uid))

        val eventRef = db.collection("events").document(eventId)

        db.runTransaction { transaction ->
            // A transaction reads everything before it writes
            val existing = transaction.get(participationRef)
            val event = transaction.get(eventRef)

            if (existing.exists()) {
                // Change the times of a sign-up, a time that is null is taken away
                val updates = hashMapOf<String, Any>("attended" to true)
                if (checkIn == null) {
                    updates["checkIn"] = FieldValue.delete()
                } else {
                    updates["checkIn"] = Timestamp(Date(checkIn))
                }
                if (checkOut == null) {
                    updates["checkOut"] = FieldValue.delete()
                } else {
                    updates["checkOut"] = Timestamp(Date(checkOut))
                }
                transaction.update(participationRef, updates)
            } else {
                // Someone who did not sign up gets a row of their own
                val data = hashMapOf(
                    "uid" to uid,
                    "eventId" to eventId,
                    "registeredAt" to FieldValue.serverTimestamp(),
                    "attended" to true
                )
                if (checkIn != null) {
                    data["checkIn"] = Timestamp(Date(checkIn))
                }
                if (checkOut != null) {
                    data["checkOut"] = Timestamp(Date(checkOut))
                }
                transaction.set(participationRef, data)
                if (event.exists()) {
                    transaction.update(eventRef, "bookedCount", (event.getLong("bookedCount") ?: 0L) + 1)
                }
            }
            null
        }
            .addOnSuccessListener { result(true, null) }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(false, e.message)
            }
    }

    /**
     * Turns a participation document into a Participants.
     *
     * An id that is not in the fields is read from the document id.
     *
     * @param doc Participation document from Firestore.
     * @return The sign-up, or null if it is missing its ids.
     */
    private fun toParticipants(doc: DocumentSnapshot): Participants? {
        var uid = doc.getString("uid")
        var eventId = doc.getString("eventId")
        val idsFromId = idsFromDocumentId(doc.id)
        if (idsFromId != null) {
            if (eventId == null) {
                eventId = idsFromId.first
            }
            if (uid == null) {
                uid = idsFromId.second
            }
        }
        if (uid == null || eventId == null) {
            return null
        }
        var attended = false
        if (doc.getBoolean("attended") == true) {
            attended = true
        }
        var registeredAt: Date? = null
        val timestamp = doc.getTimestamp("registeredAt")
        if (timestamp != null) {
            registeredAt = timestamp.toDate()
        }
        var checkIn: Date? = null
        val checkInTimestamp = doc.getTimestamp("checkIn")
        if (checkInTimestamp != null) {
            checkIn = checkInTimestamp.toDate()
        }
        var checkOut: Date? = null
        val checkOutTimestamp = doc.getTimestamp("checkOut")
        if (checkOutTimestamp != null) {
            checkOut = checkOutTimestamp.toDate()
        }
        return Participants(uid, eventId, registeredAt, attended, checkIn, checkOut, doc.getString("invalidReason"))
    }


    /**
     * Picks the people who count as participants of the event: those with both a sign in and a sign out.
     *
     * @param people Everyone who signed up for the event.
     * @return The participants, in the order they were given.
     */
    fun participants(people: List<SignUps>): List<SignUps> {
        return people.filter { it.isComplete }
    }

    /**
     * Picks the people listed on the Participants tab: everyone who has signed in, so a missing sign out can be
     * filled in. Only those in participants count.
     *
     * @param people Everyone who signed up for the event.
     * @return The people who signed in, in the order they were given.
     */
    fun signedIn(people: List<SignUps>): List<SignUps> {
        return people.filter { it.attended || it.checkIn != null }
    }

    /**
     * Reads the typed check in and out times.
     *
     * A time must be like 2026-10-24 10:30, and the check-out can not be before the check in.
     *
     * @param checkInText Check in time as typed, blank for none.
     * @param checkOutText Check out time as typed, blank for none.
     * @param zone Time zone used when reading the times.
     * @return The two times (null for a blank one) and no message, or no times and the message to show.
     */
    fun readTimes(
        checkInText: String,
        checkOutText: String,
        zone: TimeZone = TimeZone.getDefault()
    ): Triple<Long?, Long?, String?> {
        var checkIn: Long? = null
        // Any checks for isNotBlank is currently technically impossible as user are now asked to choose instead of type
        // but is till left in, in case we need it someday
        if (checkInText.isNotBlank()) {
            checkIn = Format.toFormattedDate(checkInText, zone)
            if (checkIn == null) {
                return Triple(null, null, "Check in must look like 2026-10-24 10:30")
            }
        }
        var checkOut: Long? = null
        if (checkOutText.isNotBlank()) {
            checkOut = Format.toFormattedDate(checkOutText, zone)
            if (checkOut == null) {
                return Triple(null, null, "Check out must look like 2026-10-24 10:30")
            }
        }
        if (checkIn != null && checkOut != null && checkOut < checkIn) {
            return Triple(null, null, "Check out can not be before check in")
        }
        return Triple(checkIn, checkOut, null)
    }


    /**
     * Loads everyone who signed up for the event, from the participants' collection.
     *
     * Each person's name, student ID and course full name are read from their user, found by the user id in the participation.
     * Whether they are in the club is read from the club's memberships.
     * A user that can not be read only leaves a dash.
     *
     * @param eventId id of the event.
     * @param clubId id of the club that holds the event.
     * @return The people sorted by name.
     * @throws Exception If the sign-ups can not be loaded, or if no user can be read.
     */
    suspend fun loadParticipants(eventId: String, clubId: String): List<SignUps> {
        val participants = getEventParticipants(listOf(eventId))
        val clubUids = getClubUids(clubId)

        val people = mutableListOf<SignUps>()
        var failed = 0
        var userError: String? = null

        // Each course's full name by its id, so the pies show names. If they can't be loaded the id is shown
        val courseNames = mutableMapOf<String, String>()
        try {
            for ((courseID, courseName) in CourseManager.getCourse()) {
                courseNames[courseID] = courseName
            }
        } catch (e: Exception) {
            print("Error: $e")
        }

        // One read for each person, so a user that can not be read only leaves a dash
        for ((uid, _, _, attended, checkIn1, checkOut1) in participants) {
            var name = "-"
            var studentId = "-"
            var course = ""
            try {
                val doc = db.collection(USERS).document(uid).get().await()
                val docName = doc.getString("name")
                if (docName != null) {
                    name = docName
                }
                val docStudentId = doc.get("student_id")
                if (docStudentId != null) {
                    studentId = docStudentId.toString()
                }
                val docCourse = doc.getString("course")
                if (docCourse != null) {
                    val courseName = courseNames[docCourse]
                    course = if (courseName != null) {
                        courseName
                    } else {
                        docCourse
                    }
                }
            } catch (e: Exception) {
                failed += 1
                userError = e.message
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
                SignUps(
                    uid = uid,
                    name = name,
                    studentId = studentId,
                    course = course,
                    isClubMember = clubUids.contains(uid),
                    attended = attended,
                    checkIn = checkIn,
                    checkOut = checkOut
                )
            )
        }

        if (participants.isNotEmpty() && failed == participants.size) {
            throw Exception(userError)
        }
        return Filter.sortByText(people, true) { person -> person.name }
    }

    /**
     * Loads the ids of the people who are a member or committee of the club.
     *
     * @param clubId id of the club.
     * @return The user ids. It is empty if the memberships can not be loaded.
     */
    private suspend fun getClubUids(clubId: String): Set<String> {
        var memberships = emptyList<Membership>()
        try {
            memberships = MembershipManager.getClubMembers(clubId)
        } catch (e: Exception) {
            print("Error: $e")
        }
        val clubUids = mutableSetOf<String>()
        for ((uid, _, role) in memberships) {
            if (role == MembershipRole.MEMBER || role == MembershipRole.COMMITTEE) {
                clubUids.add(uid)
            }
        }
        return clubUids
    }

    /**
     * Marks the student with this ID as a participant who checked in at that time.
     *
     * They do not need to have signed up.
     *
     * @param eventId id of the event.
     * @param studentId Student ID typed by the committee.
     * @param signUps The event's sign-ups, to check the student is not already a participant.
     * @param checkIn Check in time in milliseconds.
     * @throws IllegalArgumentException If the student ID is blank.
     * @throws IllegalStateException If the student is already a participant.
     * @throws Exception If there is no such student or the save fails.
     */
    suspend fun addParticipantByStudentId(
        eventId: String,
        studentId: String,
        signUps: List<SignUps>,
        checkIn: Long
    ) {
        if (studentId.trim().isEmpty()) {
            throw IllegalArgumentException("Enter a student ID")
        }

        val uid = findUidByStudentId(studentId)

        for ((uid1, _, _, _, _, attended) in signUps) {
            if (uid1 == uid && attended) {
                throw IllegalStateException("This student is already a participant")
            }
        }

        // saveAttendance still uses a callback, so it is waited for here
        suspendCancellableCoroutine { continuation ->
            saveAttendance(eventId, uid, checkIn, null) { success, error ->
                if (success) {
                    continuation.resume(Unit)
                } else {
                    var message = error
                    if (message == null) {
                        message = "Could not save the attendance"
                    }
                    continuation.resumeWithException(Exception(message))
                }
            }
        }
    }

    /**
     * Finds the id of the user with this student ID.
     *
     * @param studentId Student ID to look for.
     * @return The user id.
     * @throws Exception If there is no such student or the search fails.
     */
    private suspend fun findUidByStudentId(studentId: String): String {
        return MemberManager.findUserByStudentId(studentId)
    }
}
