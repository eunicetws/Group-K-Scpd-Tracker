package com.example.myapplication.participations

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Date

data class Participation(
    val uid: String,
    val eventId: String,
    val registeredAt: Date? = null,
    val attended: Boolean = false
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
     * Params: doc (participation document)
     *
     * Turns a participation document into a Participation, or null if it is missing its ids.
     */
    private fun toParticipation(doc: DocumentSnapshot): Participation? {
        val uid = doc.getString("uid")
        val eventId = doc.getString("eventId")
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
        return Participation(uid, eventId, registeredAt, attended)
    }
}
