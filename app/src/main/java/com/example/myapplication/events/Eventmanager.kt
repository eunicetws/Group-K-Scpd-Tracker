package com.example.myapplication.events

import android.util.Base64
import com.example.myapplication.memberships.MembershipManager
import com.example.myapplication.memberships.MembershipRole
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.StorageReference

object EventManager {

    private const val EVENTS = "events"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    /**
     * Params: clubId, event (event details), posters, files, result
     *
     * Creates a new event for a club as PENDING, with its posters in Firebase Storage and its files in Firestore.
     */
    fun createEvent(
        clubId: String,
        event: NewEvent,
        posters: List<PosterUpload>,
        files: List<FileUpload>,
        result: (Boolean, String?) -> Unit
    ) {
        // Check the details
        val errors = EventRules.validate(event)
        for (message in errors.values) {
            result(false, message)
            return
        }
        if (!EventRules.hasEpf(files)) {
            result(false, "Upload the EPF")
            return
        }

        // Check someone is logged in
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            result(false, "Please log in first")
            return
        }

        // Only a committee member of this club may create events for it.
        db.collection("memberships").document(MembershipManager.membershipId(clubId, uid, MembershipRole.COMMITTEE))
            .get()
            .addOnSuccessListener { membership ->
                if (!membership.exists()) {
                    result(false, "You are not a committee member of this club")
                    return@addOnSuccessListener
                }

                // Build the event data
                val sessions = mutableListOf<Map<String, Any>>()
                for ((startTime, endTime) in event.sessions) {
                    val sessionData = hashMapOf<String, Any>(
                        "startTime" to startTime,
                        "endTime" to endTime
                    )
                    sessions.add(sessionData)
                }

                val data = hashMapOf<String, Any>(
                    "clubId" to clubId,
                    "title" to event.title.trim(),
                    "description" to event.description.trim(),
                    "venue" to event.venue.trim(),
                    "startTime" to event.startTime,
                    "endTime" to event.endTime,
                    "sessions" to sessions,
                    "capacity" to event.capacity,
                    "bookedCount" to 0,
                    "pointsRequested" to event.pointsRequested,
                    "memberPrice" to event.memberPrice,
                    "nonMemberPrice" to event.nonMemberPrice,
                    "targetParticipants" to event.targetParticipants,
                    "category" to event.category,
                    "activityType" to event.activityType,
                    "posterCount" to posters.size,
                    "status" to EventStatus.PENDING.name,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )

                // Upload the posters to Storage
                val eventDocument = db.collection(EVENTS).document()
                val uploaded = mutableListOf<StorageReference>()
                uploadPosters(clubId, eventDocument.id, posters, 0, mutableListOf(), uploaded) { links, uploadError ->
                    if (links == null) {
                        deleteUploaded(uploaded)
                        result(false, uploadError)
                        return@uploadPosters
                    }

                    // Save the event, poster links and files together
                    val batch = db.batch()
                    batch.set(eventDocument, data)

                    for (index in posters.indices) {
                        val posterData = hashMapOf<String, Any>(
                            "image" to links[index],
                            "alternativeText" to posters[index].alternativeText,
                            "order" to index
                        )
                        batch.set(eventDocument.collection("posters").document(index.toString()), posterData)
                    }

                    for ((kind, name, mimeType, data1) in files) {
                        val fileData = hashMapOf<String, Any>(
                            "kind" to kind.name,
                            "name" to name,
                            "mimeType" to mimeType,
                            "data" to data1
                        )
                        batch.set(eventDocument.collection("files").document(), fileData)
                    }

                    batch.commit()
                        .addOnSuccessListener { result(true, eventDocument.id) }
                        .addOnFailureListener { e ->
                            print("Error: $e")
                            deleteUploaded(uploaded)
                            result(false, e.message)
                        }
                }
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(false, e.message)
            }
    }

    /**
     * Params: clubId, eventId, posters, index (next poster, start at 0), links (collected so far), uploaded (files to undo), done
     *
     * Uploads the posters to Firebase Storage one at a time, in order, and collects their download links.
     */
    private fun uploadPosters(
        clubId: String,
        eventId: String,
        posters: List<PosterUpload>,
        index: Int,
        links: MutableList<String>,
        uploaded: MutableList<StorageReference>,
        done: (List<String>?, String?) -> Unit
    ) {
        // Stop when every poster is uploaded
        if (index >= posters.size) {
            done(links, null)
            return
        }

        // Turn base64 back into bytes
        var bytes: ByteArray
        try {
            bytes = Base64.decode(posters[index].image, Base64.DEFAULT)
        } catch (e: IllegalArgumentException) {
            print("Error: $e")
            done(null, "Could not read poster " + (index + 1))
            return
        }

        // Upload, get the link, then do the next poster
        val reference = FirebaseStorage.getInstance().reference
            .child("posters/$clubId/$eventId/$index.jpg")
        val metadata = StorageMetadata.Builder().setContentType("image/jpeg").build()

        reference.putBytes(bytes, metadata)
            .addOnSuccessListener {
                uploaded.add(reference)
                reference.downloadUrl
                    .addOnSuccessListener { link ->
                        links.add(link.toString())
                        uploadPosters(clubId, eventId, posters, index + 1, links, uploaded, done)
                    }
                    .addOnFailureListener { e ->
                        print("Error: $e")
                        done(null, "Could not upload poster " + (index + 1))
                    }
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                done(null, "Could not upload poster " + (index + 1))
            }
    }

    /**
     * Params: uploaded (Storage files to delete)
     *
     * Deletes posters already uploaded to Firebase Storage, used when creating an event fails.
     */
    private fun deleteUploaded(uploaded: List<StorageReference>) {
        for (reference in uploaded) {
            reference.delete()
                .addOnFailureListener { e ->
                    print("Error: $e")
                }
        }
    }

    /**
     * Params: clubId, result
     *
     * Loads every event of one club, whatever its status, soonest first.
     */
    fun getClubEvents(clubId: String, result: (List<Event>, String?) -> Unit) {
        db.collection(EVENTS)
            .whereEqualTo("clubId", clubId)
            .get()
            .addOnSuccessListener { snapshot ->
                val events = snapshot.documents.mapNotNull { toEvent(it) }.sortedBy { it.startTime }
                result(events, null)
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(emptyList(), e.message)
            }
    }

    /**
     * Params: result
     *
     * Loads only APPROVED events, soonest first, for pages students see.
     */
    fun getApprovedEvents(result: (List<Event>, String?) -> Unit) {
        db.collection(EVENTS)
            .whereEqualTo("status", EventStatus.APPROVED.name)
            .get()
            .addOnSuccessListener { snapshot ->
                val events = snapshot.documents.mapNotNull { toEvent(it) }.sortedBy { it.startTime }
                result(events, null)
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(emptyList(), e.message)
            }
    }

    /**
     * Params: eventId, event (new details), result
     *
     * Changes an event's details, only while it is still PENDING.
     */
    fun updateEvent(
        eventId: String,
        event: NewEvent,
        result: (Boolean, String?) -> Unit
    ) {
        // Check the details
        val errors = EventRules.validate(event)
        for (message in errors.values) {
            result(false, message)
            return
        }

        // Build the new dates
        val sessions = mutableListOf<Map<String, Any>>()
        for ((startTime, endTime) in event.sessions) {
            val sessionData = hashMapOf<String, Any>(
                "startTime" to startTime,
                "endTime" to endTime
            )
            sessions.add(sessionData)
        }

        // Save only if the event is still pending
        val ref = db.collection(EVENTS).document(eventId)
        db.runTransaction { tx ->
            val status = readStatus(tx.get(ref))
            if (!EventRules.canEdit(status)) {
                throw IllegalStateException("This event is ${status.name.lowercase()} and can no longer be edited")
            }
            tx.update(
                ref,
                mapOf(
                    "title" to event.title.trim(),
                    "description" to event.description.trim(),
                    "venue" to event.venue.trim(),
                    "startTime" to event.startTime,
                    "endTime" to event.endTime,
                    "sessions" to sessions,
                    "capacity" to event.capacity,
                    "pointsRequested" to event.pointsRequested,
                    "memberPrice" to event.memberPrice,
                    "nonMemberPrice" to event.nonMemberPrice,
                    "targetParticipants" to event.targetParticipants,
                    "category" to event.category,
                    "activityType" to event.activityType
                )
            )
            null
        }
            .addOnSuccessListener { result(true, null) }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(false, e.message)
            }
    }

    /**
     * Params: eventId, result
     *
     * Cancels an event. The only change allowed after approval.
     */
    fun cancelEvent(eventId: String, result: (Boolean, String?) -> Unit) {
        // Cancel only if the status allows it
        val ref = db.collection(EVENTS).document(eventId)
        db.runTransaction { tx ->
            val status = readStatus(tx.get(ref))
            if (!EventRules.canCancel(status)) {
                throw IllegalStateException("This event is ${status.name.lowercase()} and cannot be cancelled")
            }
            tx.update(ref, "status", EventStatus.CANCELLED.name)
            null
        }
            .addOnSuccessListener { result(true, null) }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(false, e.message)
            }
    }

    /**
     * Params: eventIds, result
     *
     * Loads the events with these ids, up to 30 per Firestore query. Missing events are skipped.
     */
    fun getEventsByIds(eventIds: List<String>, result: (List<Event>, String?) -> Unit) {
        if (eventIds.isEmpty()) {
            result(emptyList(), null)
            return
        }

        // Split into groups of 30, the most one query can ask for
        val groups = eventIds.chunked(30)
        val events = mutableListOf<Event>()
        var finished = 0
        var error: String? = null

        for (group in groups) {
            db.collection(EVENTS)
                .whereIn(FieldPath.documentId(), group)
                .get()
                .addOnSuccessListener { snapshot ->
                    for (doc in snapshot.documents) {
                        val event = toEvent(doc)
                        if (event != null) {
                            events.add(event)
                        }
                    }
                    finished += 1
                    if (finished == groups.size) {
                        result(events, error)
                    }
                }
                .addOnFailureListener { e ->
                    print("Error: $e")
                    error = e.message
                    finished += 1
                    if (finished == groups.size) {
                        result(events, error)
                    }
                }
        }
    }

    /**
     * Params: eventId, result
     *
     * Loads all of an event's posters, in the order they were added.
     */
    fun getPosters(eventId: String, result: (List<PosterUpload>, String?) -> Unit) {
        db.collection(EVENTS).document(eventId).collection("posters")
            .orderBy("order")
            .get()
            .addOnSuccessListener { snapshot ->
                val posters = mutableListOf<PosterUpload>()
                for (doc in snapshot.documents) {
                    val image = doc.getString("image")
                    var alternativeText = doc.getString("alternativeText")
                    if (alternativeText == null) {
                        alternativeText = ""
                    }
                    if (image != null) {
                        posters.add(PosterUpload(image, alternativeText))
                    }
                }
                result(posters, null)
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(emptyList(), e.message)
            }
    }

    /**
     * Params: eventId, result
     *
     * Loads an event's first poster, as a Storage link or older base64 text.
     */
    fun getFirstPoster(eventId: String, result: (PosterUpload?) -> Unit) {
        db.collection(EVENTS).document(eventId).collection("posters").document("0")
            .get()
            .addOnSuccessListener { doc ->
                val image = doc.getString("image")
                if (image == null) {
                    result(null)
                } else {
                    var alternativeText = doc.getString("alternativeText")
                    if (alternativeText == null) {
                        alternativeText = ""
                    }
                    result(PosterUpload(image, alternativeText))
                }
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(null)
            }
    }

    /**
     * Params: doc (event document)
     *
     * Reads an event's status, or throws if the event is missing or the status is invalid.
     */
    private fun readStatus(doc: DocumentSnapshot): EventStatus {
        if (!doc.exists()) throw IllegalStateException("Event not found")
        return EventStatus.entries.firstOrNull { it.name == doc.getString("status") }
            ?: throw IllegalStateException("Event has an invalid status")
    }

    /**
     * Params: doc (event document)
     *
     * Turns a Firestore document into an Event with its id filled in.
     */
    private fun toEvent(doc: DocumentSnapshot): Event? =
        doc.toObject(Event::class.java)?.copy(id = doc.id)
}
