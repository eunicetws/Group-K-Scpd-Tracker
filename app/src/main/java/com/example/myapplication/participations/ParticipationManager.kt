package com.example.myapplication.participations

import com.google.firebase.firestore.DocumentSnapshot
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
