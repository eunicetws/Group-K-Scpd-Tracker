package com.example.myapplication.participations

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Date

data class Participation(
    val uid: String,
    val eventId: String,
    val registeredAt: Date? = null,
    val attended: Boolean = false,
    // When the participant checked in and out of the event, null if not saved
    val checkIn: Date? = null,
    val checkOut: Date? = null
)

object ParticipationManager {

    private const val PARTICIPATIONS = "participations"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    /**
     * Params: eventId, uid
     *
     * The participation document id, one per user per event.
     */
    fun participationId(eventId: String, uid: String): String {
        return eventId + "_" + uid
    }

    /**
     * Params: eventId, result (how many attended, and an error message if it could not be counted)
     *
     * Counts the people who signed up for the event and attended it.
     */
    fun countAttended(eventId: String, result: (Int, String?) -> Unit) {
        db.collection(PARTICIPATIONS)
            .whereEqualTo("eventId", eventId)
            .whereEqualTo("attended", true)
            .get()
            .addOnSuccessListener { snapshot ->
                result(snapshot.size(), null)
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(0, e.message)
            }
    }

    /**
     * Params: documentId (a participation document id)
     *
     * Reads the event id and the user id out of an id made by participationId, which is the event id,
     * an underscore and the user id. Null if the id is not in that form. Some sign-ups were saved without
     * the eventId or uid field, so the id is the one thing they always have.
     */
    fun idsFromDocumentId(documentId: String): Pair<String, String>? {
        val separator = documentId.indexOf("_")
        if (separator <= 0 || separator == documentId.length - 1) {
            return null
        }
        return Pair(documentId.substring(0, separator), documentId.substring(separator + 1))
    }

    /**
     * Params: eventIds, result
     *
     * Loads every sign-up for these events, whether the person attended or not. Each event is asked for by
     * the start of the document id (the event id and an underscore), so a sign-up is found even if it was
     * saved without an eventId field. If one query fails the others are still returned, with the error message.
     */
    fun getParticipationsForEvents(eventIds: List<String>, result: (List<Participation>, String?) -> Unit) {
        if (eventIds.isEmpty()) {
            result(emptyList(), null)
            return
        }

        val participations = mutableListOf<Participation>()
        var finished = 0
        var error: String? = null

        for (eventId in eventIds) {
            val prefix = eventId + "_"
            db.collection(PARTICIPATIONS)
                .orderBy(FieldPath.documentId())
                .startAt(prefix)
                .endAt(prefix + "")
                .get()
                .addOnSuccessListener { snapshot ->
                    for (doc in snapshot.documents) {
                        val participation = toParticipation(doc)
                        if (participation != null) {
                            participations.add(participation)
                        }
                    }
                    finished += 1
                    if (finished == eventIds.size) {
                        result(participations, error)
                    }
                }
                .addOnFailureListener { e ->
                    print("Error: $e")
                    error = e.message
                    finished += 1
                    if (finished == eventIds.size) {
                        result(participations, error)
                    }
                }
        }
    }

    /**
     * Params: uid, result
     *
     * Loads every event the user signed up for, attended or not.
     */
    fun getParticipations(uid: String, result: (List<Participation>, String?) -> Unit) {
        db.collection(PARTICIPATIONS)
            .whereEqualTo("uid", uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val participations = mutableListOf<Participation>()
                for (doc in snapshot.documents) {
                    val participation = toParticipation(doc)
                    if (participation != null) {
                        participations.add(participation)
                    }
                }
                result(participations, null)
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(emptyList(), e.message)
            }
    }

    /**
     * Params: eventId, uid, result
     *
     * True if the user has signed up for the event.
     */
    fun isSignedUp(eventId: String, uid: String, result: (Boolean) -> Unit) {
        db.collection(PARTICIPATIONS).document(participationId(eventId, uid))
            .get()
            .addOnSuccessListener { doc -> result(doc.exists()) }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(false)
            }
    }

    /**
     * Params: eventId, uid, result
     *
     * Signs the user up: adds their participation row and 1 to the event's bookedCount together,
     * so the event can never go over its capacity.
     */
    fun signUp(eventId: String, uid: String, result: (Boolean, String?) -> Unit) {
        val eventRef = db.collection("events").document(eventId)
        val participationRef = db.collection(PARTICIPATIONS).document(participationId(eventId, uid))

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
            if (capacity > 0 && booked >= capacity) {
                throw IllegalStateException("This event is full")
            }
            val endTime = event.getLong("endTime")
            if (endTime != null && endTime <= System.currentTimeMillis()) {
                throw IllegalStateException("This event has ended")
            }

            // Save the sign-up and count it
            val data = hashMapOf<String, Any>(
                "uid" to uid,
                "eventId" to eventId,
                "registeredAt" to FieldValue.serverTimestamp(),
                "attended" to false
            )
            transaction.set(participationRef, data)
            transaction.update(eventRef, "bookedCount", booked + 1)
            null
        }
            .addOnSuccessListener { result(true, null) }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(false, e.message)
            }
    }

    /**
     * Params: eventId, uid, result
     *
     * Cancels the user's sign-up
     * Cannot cancel once attendance is signed.
     */
    fun cancel(eventId: String, uid: String, result: (Boolean, String?) -> Unit) {
        val eventRef = db.collection("events").document(eventId)
        val participationRef = db.collection(PARTICIPATIONS).document(participationId(eventId, uid))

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
     * Params: eventId, uid, result
     *
     * Takes a person off an event's sign-ups, for the club's committee. Removes their participation row and
     * 1 from the event's bookedCount together. Unlike cancel, it works even if their attendance was marked.
     */
    fun removeSignUp(eventId: String, uid: String, result: (Boolean, String?) -> Unit) {
        val eventRef = db.collection("events").document(eventId)
        val participationRef = db.collection(PARTICIPATIONS).document(participationId(eventId, uid))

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
     * Params: eventId, uid, checkIn (milliseconds, null if none), checkOut (milliseconds, null if none), result
     *
     * Marks a person as a participant of the event, with the times they checked in and out. If they had
     * signed up, their row is updated. If not, a row is made for them. A time of null takes that time away.
     */
    fun saveAttendance(
        eventId: String,
        uid: String,
        checkIn: Long?,
        checkOut: Long?,
        result: (Boolean, String?) -> Unit
    ) {
        val participationRef = db.collection(PARTICIPATIONS).document(participationId(eventId, uid))

        db.runTransaction { transaction ->
            val existing = transaction.get(participationRef)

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
                val data = hashMapOf<String, Any>(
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
     * Params: doc (participation document)
     *
     * Turns a participation document into a Participation, or null if it is missing its ids. An id that is
     * not in the fields is read from the document id.
     */
    private fun toParticipation(doc: DocumentSnapshot): Participation? {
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
        return Participation(uid, eventId, registeredAt, attended, checkIn, checkOut)
    }
}
