package com.example.myapplication.events

import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventStatus

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source

// The s-CPD office's side: see the pending events, approve or reject them.
// Same callback style as EventManager. The Firestore rules are the real protection
// (only a user whose users/{uid} document has role = "ADMIN" may change an event's
// status), the admin check here only gives a clear message.
object AdminEventManager {

    private const val EVENTS = "events"
    private const val ADMIN_ROLE = "ADMIN"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private val currentUid: String?
        get() = FirebaseAuth.getInstance().currentUser?.uid

    // (isAdmin, error). The role is set by hand in the Firebase console, never by the app.
    fun isAdmin(result: (Boolean, String?) -> Unit) {
        val uid = currentUid
        if (uid == null) {
            result(false, "Please log in first")
            return
        }
        db.collection("users").document(uid)
            .get(Source.SERVER)
            .addOnSuccessListener { user -> result(user.getString("role") == ADMIN_ROLE, null) }
            .addOnFailureListener { e -> result(false, e.message) }
    }

    // Everything waiting for a decision, soonest event first.
    fun getPendingEvents(result: (List<Event>, String?) -> Unit) {
        db.collection(EVENTS)
            .whereEqualTo("status", EventStatus.PENDING.name)
            .get()
            .addOnSuccessListener { snapshot ->
                val events = snapshot.documents.mapNotNull { toEvent(it) }.sortedBy { it.startTime }
                result(events, null)
            }
            .addOnFailureListener { e -> result(emptyList(), e.message) }
    }

    fun approveEvent(eventId: String, result: (Boolean, String?) -> Unit) {
        decide(eventId, EventStatus.APPROVED, null, result)
    }

    fun rejectEvent(eventId: String, reason: String, result: (Boolean, String?) -> Unit) {
        val error = EventReview.validateRejectionReason(reason)
        if (error != null) {
            result(false, error)
            return
        }
        decide(eventId, EventStatus.REJECTED, reason.trim(), result)
    }

    // The status is re-read inside a transaction, so two admins cannot both decide the same
    // event, and nobody can overwrite an event the club cancelled a moment ago.
    private fun decide(
        eventId: String,
        newStatus: EventStatus,
        reason: String?,
        result: (Boolean, String?) -> Unit
    ) {
        val reviewer = currentUid
        if (reviewer == null) {
            result(false, "Please log in first")
            return
        }

        val ref = db.collection(EVENTS).document(eventId)
        db.runTransaction { tx ->
            val snapshot = tx.get(ref)
            if (!snapshot.exists()) throw IllegalStateException("Event not found")

            val status = EventStatus.entries.firstOrNull { it.name == snapshot.getString("status") }
                ?: throw IllegalStateException("Event has an invalid status")
            if (!EventReview.canDecide(status)) {
                throw IllegalStateException("This event is already ${status.name.lowercase()}")
            }

            val changes = hashMapOf<String, Any>(
                "status" to newStatus.name,
                "reviewedBy" to reviewer,
                "reviewedAt" to FieldValue.serverTimestamp()
            )
            if (reason != null) changes["rejectionReason"] = reason
            tx.update(ref, changes)
            null
        }
            .addOnSuccessListener { result(true, null) }
            .addOnFailureListener { e -> result(false, e.message) }
    }

    private fun toEvent(doc: DocumentSnapshot): Event? =
        doc.toObject(Event::class.java)?.copy(id = doc.id)
}