package com.example.myapplication.events

import com.example.myapplication.events.properties.withSessionDates
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventReview
import com.example.myapplication.events.properties.EventStatus

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source

/**
 * The s-CPD office's side of events: loading the events to review, and approving or rejecting them.
 *
 * The Firestore rules are the real protection, because only a user whose users document has the role ADMIN may
 * change an event's status. The admin check here only gives a clear message.
 *
 * @property EVENTS Name of the Firestore collection that holds the events.
 * @property ADMIN_ROLE The role value that marks an admin, set by hand in the Firebase console.
 */
object AdminEventManager {

    private const val EVENTS = "events"
    private const val ADMIN_ROLE = "ADMIN"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    private val currentUid: String?
        get() = FirebaseAuth.getInstance().currentUser?.uid

    /**
     * Checks with the server whether the logged-in user is an admin. The role is set by hand in the Firebase
     * console, never by the app.
     *
     * @param result Called with true and null if the user is an admin, false and null if not, or false and the
     * error message if it could not be checked.
     */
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

    /**
     * Loads every event waiting for a decision, and those already approved or rejected.
     *
     * @param result Called with the events, soonest first, and null, or an empty list and the error message.
     */
    fun getReviewEvents(result: (List<Event>, String?) -> Unit) {
        val statuses = listOf(EventStatus.PENDING, EventStatus.APPROVED, EventStatus.REJECTED)
        db.collection(EVENTS)
            .whereIn("status", statuses.map { it.name })
            .get()
            .addOnSuccessListener { snapshot ->
                val events = snapshot.documents.mapNotNull { toEvent(it) }.sortedBy { it.startTime }
                result(events, null)
            }
            .addOnFailureListener { e -> result(emptyList(), e.message) }
    }

    /**
     * Listens to the pending, approved and rejected events, so the approval pages stay up to date while open,
     * for example when a club submits an event.
     *
     * @param result Called with the events, soonest first, and null, or an empty list and the error message,
     * each time they change.
     * @return A function that stops listening, call it when the page is closed.
     */
    fun listenForReviewEvents(result: (List<Event>, String?) -> Unit): () -> Unit {
        val statuses = listOf(EventStatus.PENDING, EventStatus.APPROVED, EventStatus.REJECTED)
        val listener = db.collection(EVENTS)
            .whereIn("status", statuses.map { it.name })
            .addSnapshotListener { snapshot, e ->
                if (snapshot == null) {
                    result(emptyList(), e?.message)
                } else {
                    result(snapshot.documents.mapNotNull { toEvent(it) }.sortedBy { it.startTime }, null)
                }
            }
        return { listener.remove() }
    }

    /**
     * Approves a pending event. The comment is optional when approving.
     *
     * @param eventId Id of the event.
     * @param comment The admin's comment for the club, or blank for none.
     * @param result Called with true and null if it worked, otherwise false and the error message.
     */
    fun approveEvent(eventId: String, comment: String, result: (Boolean, String?) -> Unit) {
        decide(eventId, EventStatus.APPROVED, comment.trim().ifEmpty { null }, result)
    }

    /**
     * Rejects a pending event. A reason is required, so the club knows what to fix.
     *
     * @param eventId Id of the event.
     * @param reason Why the event was rejected, checked with EventReview.validateRejectionReason.
     * @param result Called with true and null if it worked, otherwise false and the error message.
     */
    fun rejectEvent(eventId: String, reason: String, result: (Boolean, String?) -> Unit) {
        val error = EventReview.validateRejectionReason(reason)
        if (error != null) {
            result(false, error)
            return
        }
        decide(eventId, EventStatus.REJECTED, reason.trim(), result)
    }

    /**
     * Saves an admin's decision with who made it and when. The status is read again inside a transaction, so two
     * admins cannot both decide the same event, and nobody can overwrite an event the club cancelled a moment ago.
     *
     * @param eventId Id of the event.
     * @param newStatus APPROVED or REJECTED.
     * @param reason The comment the club sees, or null to remove an earlier one.
     * @param result Called with true and null if it worked, otherwise false and the error message.
     */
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

        val email = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val ref = db.collection(EVENTS).document(eventId)
        db.runTransaction { tx ->
            val name = tx.get(db.collection("users").document(reviewer)).getString("name").orEmpty()
            val snapshot = tx.get(ref)
            if (!snapshot.exists()) throw IllegalStateException("Event not found")

            val status = EventStatus.entries.firstOrNull { it.name == snapshot.getString("status") }
                ?: throw IllegalStateException("Event has an invalid status")
            if (!EventReview.canDecide(status)) {
                throw IllegalStateException("This event is already ${status.name.lowercase()}")
            }

            val changes = hashMapOf(
                "status" to newStatus.name,
                "reviewedBy" to reviewer,
                "reviewedByName" to name,
                "reviewedByEmail" to email,
                "reviewedAt" to FieldValue.serverTimestamp(),
                // The comment the club sees, none takes away an old one
                "rejectionReason" to (reason ?: FieldValue.delete())
            )
            tx.update(ref, changes)
            null
        }
            .addOnSuccessListener { result(true, null) }
            .addOnFailureListener { e -> result(false, e.message) }
    }

    /**
     * Turns an event document into an Event, with its id and dates filled in.
     *
     * @param doc The event's document.
     * @return The event, or null if the document can not be read as one.
     */
    private fun toEvent(doc: DocumentSnapshot): Event? =
        doc.toObject(Event::class.java)?.copy(id = doc.id)?.withSessionDates()
}