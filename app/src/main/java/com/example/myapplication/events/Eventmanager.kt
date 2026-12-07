package com.example.myapplication.events

import android.util.Base64
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.NewEvent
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

        saveEvent(clubId, event, posters, files, EventStatus.PENDING, result)
    }

    /**
     * Params: clubId, event (event details so far), posters, files, result
     *
     * Saves an unfinished event for a club as a DRAFT. Only the title is needed, so there is no EPF
     * check and the dates can be missing. A draft is not shown to students.
     */
    fun saveDraft(
        clubId: String,
        event: NewEvent,
        posters: List<PosterUpload>,
        files: List<FileUpload>,
        result: (Boolean, String?) -> Unit
    ) {
        val errors = EventRules.validateDraft(event)
        for (message in errors.values) {
            result(false, message)
            return
        }

        saveEvent(clubId, event, posters, files, EventStatus.DRAFT, result)
    }

    /**
     * Params: result (told if nobody is logged in), onLoggedIn (given the user's id)
     *
     * Checks someone is logged in, then calls onLoggedIn. There is no committee check here, the user
     * only reaches these pages after switching to committee, and Firestore's rules decide who may write.
     */
    private fun requireLogin(result: (Boolean, String?) -> Unit, onLoggedIn: (String) -> Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            result(false, "Please log in first")
            return
        }
        onLoggedIn(uid)
    }

    /**
     * Params: clubId, event, posters, files, status (PENDING or DRAFT), result
     *
     * Checks the user is logged in, then saves the event with its posters and files.
     */
    private fun saveEvent(
        clubId: String,
        event: NewEvent,
        posters: List<PosterUpload>,
        files: List<FileUpload>,
        status: EventStatus,
        result: (Boolean, String?) -> Unit
    ) {
        requireLogin(result) { uid ->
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
                    "status" to status.name,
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
    }

    // How long Storage keeps retrying a poster before giving up, the default is minutes and the user waits
    private const val STORAGE_RETRY_MILLIS = 15_000L

    /**
     * Params: clubId, eventId, posters, index (next poster, start at 0), links (collected so far), uploaded (files to undo),
     * fileTag (start of the file name), useStorage (false once Storage has failed), done
     *
     * Uploads the posters to Firebase Storage one at a time, in order, and collects their download links.
     * If Storage can not be used (not set up, not allowed or no plan for it), the poster is kept as base64
     * text in its own poster document instead, which the app can already show. Posters are kept under
     * 600 KB, so it fits in a Firestore document.
     */
    private fun uploadPosters(
        clubId: String,
        eventId: String,
        posters: List<PosterUpload>,
        index: Int,
        links: MutableList<String>,
        uploaded: MutableList<StorageReference>,
        fileTag: String = "",
        useStorage: Boolean = true,
        done: (List<String>?, String?) -> Unit
    ) {
        // Stop when every poster is uploaded
        if (index >= posters.size) {
            done(links, null)
            return
        }

        // A poster that is already a link was uploaded before, keep it as it is
        if (EventMedia.isLink(posters[index].image)) {
            links.add(posters[index].image.trim())
            uploadPosters(clubId, eventId, posters, index + 1, links, uploaded, fileTag, useStorage, done)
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

        // Storage already failed for an earlier poster, so keep this one as text without waiting again
        if (!useStorage) {
            links.add(posters[index].image)
            uploadPosters(clubId, eventId, posters, index + 1, links, uploaded, fileTag, false, done)
            return
        }

        // Upload, get the link, then do the next poster
        val storage = FirebaseStorage.getInstance()
        storage.maxUploadRetryTimeMillis = STORAGE_RETRY_MILLIS
        val reference = storage.reference.child("posters/$clubId/$eventId/$fileTag$index.jpg")
        val metadata = StorageMetadata.Builder().setContentType("image/jpeg").build()

        reference.putBytes(bytes, metadata)
            .addOnSuccessListener {
                uploaded.add(reference)
                reference.downloadUrl
                    .addOnSuccessListener { link ->
                        links.add(link.toString())
                        uploadPosters(clubId, eventId, posters, index + 1, links, uploaded, fileTag, true, done)
                    }
                    .addOnFailureListener { e ->
                        print("Error: $e")
                        links.add(posters[index].image)
                        uploadPosters(clubId, eventId, posters, index + 1, links, uploaded, fileTag, false, done)
                    }
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                links.add(posters[index].image)
                uploadPosters(clubId, eventId, posters, index + 1, links, uploaded, fileTag, false, done)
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
     * Params: eventId, event (new details), posters, files, status (DRAFT or PENDING), result
     *
     * Saves the club's changes to a draft or pending event, with its posters and files replaced by the
     * ones given. DRAFT keeps it a draft and only needs a title. PENDING needs every detail and the EPF,
     * so it also sends a draft for approval. Only while the event is still a draft or pending.
     */
    fun saveChanges(
        eventId: String,
        clubId: String,
        event: NewEvent,
        posters: List<PosterUpload>,
        files: List<FileUpload>,
        status: EventStatus,
        result: (Boolean, String?) -> Unit
    ) {
        // Check the details for what the event is being saved as
        if (status == EventStatus.DRAFT) {
            val draftErrors = EventRules.validateDraft(event)
            for (message in draftErrors.values) {
                result(false, message)
                return
            }
        } else if (status == EventStatus.PENDING) {
            val errors = EventRules.validate(event)
            for (message in errors.values) {
                result(false, message)
                return
            }
            if (!EventRules.hasEpf(files)) {
                result(false, "Upload the EPF")
                return
            }
        } else {
            result(false, "An event can only be saved as a draft or sent for approval")
            return
        }

        requireLogin(result) {
            writeChanges(eventId, clubId, event, posters, files, status, result)
        }
    }

    /**
     * Params: eventId, clubId, event, posters, files, status (DRAFT or PENDING), result
     *
     * Replaces the event's details, posters and files, once the user is known to be logged in.
     */
    private fun writeChanges(
        eventId: String,
        clubId: String,
        event: NewEvent,
        posters: List<PosterUpload>,
        files: List<FileUpload>,
        status: EventStatus,
        result: (Boolean, String?) -> Unit
    ) {
        val eventDocument = db.collection(EVENTS).document(eventId)
        val postersCollection = eventDocument.collection("posters")
        val filesCollection = eventDocument.collection("files")

        // Load the old posters and files, they are replaced by the new ones
        postersCollection.get()
            .addOnSuccessListener { oldPosters ->
                filesCollection.get()
                    .addOnSuccessListener { oldFiles ->
                        // New posters get their own file names, so a poster that is kept is never overwritten
                        val fileTag = System.currentTimeMillis().toString() + "_"
                        val uploaded = mutableListOf<StorageReference>()
                        uploadPosters(clubId, eventId, posters, 0, mutableListOf(), uploaded, fileTag) { links, uploadError ->
                            if (links == null) {
                                deleteUploaded(uploaded)
                                result(false, uploadError)
                                return@uploadPosters
                            }

                            val sessions = mutableListOf<Map<String, Any>>()
                            for ((startTime, endTime) in event.sessions) {
                                val sessionData = hashMapOf<String, Any>(
                                    "startTime" to startTime,
                                    "endTime" to endTime
                                )
                                sessions.add(sessionData)
                            }

                            val changes = hashMapOf<String, Any>(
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
                                "activityType" to event.activityType,
                                "posterCount" to posters.size,
                                "status" to status.name
                            )
                            // Sent for approval again, so the old denial no longer applies
                            if (status == EventStatus.PENDING) {
                                changes["rejectionReason"] = FieldValue.delete()
                            }

                            // Save only if the event is still a draft or pending
                            db.runTransaction { tx ->
                                val currentStatus = readStatus(tx.get(eventDocument))
                                if (!EventRules.canEdit(currentStatus)) {
                                    throw IllegalStateException("This event is ${currentStatus.name.lowercase()} and can no longer be edited")
                                }
                                tx.update(eventDocument, changes)

                                // Poster documents are numbered 0, 1, 2, so only the extra old ones are deleted
                                for (oldPoster in oldPosters.documents) {
                                    val number = oldPoster.id.toIntOrNull()
                                    if (number == null || number >= posters.size) {
                                        tx.delete(oldPoster.reference)
                                    }
                                }
                                for (index in posters.indices) {
                                    val posterData = hashMapOf<String, Any>(
                                        "image" to links[index],
                                        "alternativeText" to posters[index].alternativeText,
                                        "order" to index
                                    )
                                    tx.set(postersCollection.document(index.toString()), posterData)
                                }

                                for (oldFile in oldFiles.documents) {
                                    tx.delete(oldFile.reference)
                                }
                                for ((kind, name, mimeType, data) in files) {
                                    val fileData = hashMapOf<String, Any>(
                                        "kind" to kind.name,
                                        "name" to name,
                                        "mimeType" to mimeType,
                                        "data" to data
                                    )
                                    tx.set(filesCollection.document(), fileData)
                                }
                                null
                            }
                                .addOnSuccessListener {
                                    deleteUnusedPosters(oldPosters.documents, links)
                                    result(true, eventId)
                                }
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
            .addOnFailureListener { e ->
                print("Error: $e")
                result(false, e.message)
            }
    }

    /**
     * Params: oldPosters (poster documents before the change), keptLinks (poster links still in use)
     *
     * Deletes the Storage files of posters that were removed from the event.
     */
    private fun deleteUnusedPosters(oldPosters: List<DocumentSnapshot>, keptLinks: List<String>) {
        for (oldPoster in oldPosters) {
            val image = oldPoster.getString("image")
            if (image != null && EventMedia.isLink(image) && !keptLinks.contains(image)) {
                FirebaseStorage.getInstance().getReferenceFromUrl(image).delete()
                    .addOnFailureListener { e ->
                        print("Error: $e")
                    }
            }
        }
    }

    /**
     * Params: eventId
     *
     * Counts one view of the event, when a student opens it. If it can not be saved nothing is shown,
     * a missed view is not worth an error.
     */
    fun recordView(eventId: String) {
        db.collection(EVENTS).document(eventId)
            .update("views", FieldValue.increment(1))
            .addOnFailureListener { e ->
                print("Error: $e")
            }
    }

    /**
     * Params: eventId, clubId, result
     *
     * Sends a denied event back for approval as it is, as PENDING. The admin's old comment is cleared.
     */
    fun resubmit(eventId: String, clubId: String, result: (Boolean, String?) -> Unit) {
        requireLogin(result) {
            val eventDocument = db.collection(EVENTS).document(eventId)
            db.runTransaction { tx ->
                val status = readStatus(tx.get(eventDocument))
                if (!EventRules.canResubmit(status)) {
                    throw IllegalStateException("This event is ${status.name.lowercase()} and cannot be resubmitted")
                }
                tx.update(
                    eventDocument,
                    mapOf(
                        "status" to EventStatus.PENDING.name,
                        "rejectionReason" to FieldValue.delete()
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
    }

    /**
     * Params: eventId, result
     *
     * Deletes a draft with its posters and files. Only a draft can be deleted, any other event
     * can only be cancelled.
     */
    fun deleteDraft(eventId: String, result: (Boolean, String?) -> Unit) {
        val eventDocument = db.collection(EVENTS).document(eventId)

        // Deleting the event does not delete its posters and files, so they are loaded to delete too
        eventDocument.collection("posters").get()
            .addOnSuccessListener { posters ->
                eventDocument.collection("files").get()
                    .addOnSuccessListener { files ->
                        // Delete only if the event is still a draft
                        db.runTransaction { tx ->
                            val status = readStatus(tx.get(eventDocument))
                            if (!EventRules.canDelete(status)) {
                                throw IllegalStateException("This event is ${status.name.lowercase()} and cannot be deleted")
                            }
                            for (poster in posters.documents) {
                                tx.delete(poster.reference)
                            }
                            for (file in files.documents) {
                                tx.delete(file.reference)
                            }
                            tx.delete(eventDocument)
                            null
                        }
                            .addOnSuccessListener {
                                deleteUnusedPosters(posters.documents, emptyList())
                                result(true, null)
                            }
                            .addOnFailureListener { e ->
                                print("Error: $e")
                                result(false, e.message)
                            }
                    }
                    .addOnFailureListener { e ->
                        print("Error: $e")
                        result(false, e.message)
                    }
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(false, e.message)
            }
    }

    /**
     * Params: eventId, result
     *
     * Loads an event's files, the EPF and its attachments.
     */
    fun getFiles(eventId: String, result: (List<FileUpload>, String?) -> Unit) {
        db.collection(EVENTS).document(eventId).collection("files")
            .get()
            .addOnSuccessListener { snapshot ->
                val files = mutableListOf<FileUpload>()
                for (doc in snapshot.documents) {
                    val kindName = doc.getString("kind")
                    val name = doc.getString("name")
                    val mimeType = doc.getString("mimeType")
                    val data = doc.getString("data")
                    var kind: FileKind? = null
                    for (possibleKind in FileKind.entries) {
                        if (possibleKind.name == kindName) {
                            kind = possibleKind
                        }
                    }
                    if (kind != null && name != null && mimeType != null && data != null) {
                        files.add(FileUpload(kind, name, mimeType, data))
                    }
                }
                result(files, null)
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(emptyList(), e.message)
            }
    }

    /**
     * Params: eventId, event (new details), result
     *
     * Changes an event's details, only while it is still a draft or pending.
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
            val document = tx.get(ref)
            val status = readStatus(document)
            if (!EventRules.canCancel(status)) {
                throw IllegalStateException("This event is ${status.name.lowercase()} and cannot be cancelled")
            }
            // An event that is over can not be cancelled
            val endTime = document.getLong("endTime")
            if (endTime != null && !EventRules.canCancelAt(status, endTime, System.currentTimeMillis())) {
                throw IllegalStateException("This event is over and cannot be cancelled")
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
