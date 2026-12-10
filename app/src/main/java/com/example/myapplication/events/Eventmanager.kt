package com.example.myapplication.events

import com.example.myapplication.events.properties.EventRules
import android.util.Base64
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.FileKind
import com.example.myapplication.events.properties.FileUpload
import com.example.myapplication.events.properties.NewEvent
import com.example.myapplication.events.properties.PosterUpload
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.StorageReference
import kotlinx.coroutines.tasks.await

// EventMedia is plain code, not suspend, but reading and shrinking an image is slow,
// so it runs on a background thread with withContext to keep the screen from freezing.

/**
 * Creates, changes and loads events in the events collection, with their posters and files.
 *
 * @property EVENTS Name of the events collection.
 */
object EventManager {

    private const val EVENTS = "events"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    /**
     * Creates a new event for a club as PENDING, with its posters in Firebase Storage and its files in Firestore.
     *
     * @param clubId id of the club that holds the event.
     * @param event Details of the event.
     * @param posters Posters of the event.
     * @param files EPF and attachments of the event.
     * @return id of the new event.
     * @throws Exception If a detail is wrong, the EPF is missing, nobody is logged in or the save fails.
     */
    suspend fun createEvent(
        clubId: String,
        event: NewEvent,
        posters: List<PosterUpload>,
        files: List<FileUpload>
    ): String {
        // Check the details
        val errors = EventRules.validate(event)
        for (message in errors.values) {
            throw Exception(message)
        }
        if (!EventRules.hasEpf(files)) {
            throw Exception("Upload the EPF")
        }

        return saveEvent(clubId, event, posters, files, EventStatus.PENDING)
    }

    /**
     * Saves an unfinished event for a club as a DRAFT.
     *
     * Only the title is needed, so there is no EPF check and the dates can be missing. A draft is not shown to students.
     *
     * @param clubId id of the club that holds the event.
     * @param event Details of the event so far.
     * @param posters Posters of the event.
     * @param files EPF and attachments of the event.
     * @return id of the new draft.
     * @throws Exception If the title is missing, nobody is logged in or the save fails.
     */
    suspend fun saveDraft(
        clubId: String,
        event: NewEvent,
        posters: List<PosterUpload>,
        files: List<FileUpload>
    ): String {
        val errors = EventRules.validateDraft(event)
        for (message in errors.values) {
            throw Exception(message)
        }

        return saveEvent(clubId, event, posters, files, EventStatus.DRAFT)
    }

    /**
     * Checks someone is logged in.
     *
     * There is no committee check here, the user only reaches these pages after switching to committee, and
     * Firestore's rules decide who may write.
     *
     * @return id of the logged in user.
     * @throws Exception If nobody is logged in.
     */
    private fun requireLogin(): String {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            throw Exception("Please log in first")
        }
        return user.uid
    }

    /**
     * Checks the user is logged in, then saves the event with its posters and files.
     *
     * @param clubId id of the club that holds the event.
     * @param event Details of the event.
     * @param posters Posters of the event.
     * @param files EPF and attachments of the event.
     * @param status Status to save the event as, PENDING or DRAFT.
     * @return id of the new event.
     * @throws Exception If nobody is logged in or the save fails. Posters already uploaded are deleted again.
     */
    private suspend fun saveEvent(
        clubId: String,
        event: NewEvent,
        posters: List<PosterUpload>,
        files: List<FileUpload>,
        status: EventStatus
    ): String {
        val uid = requireLogin()

        // Build the event data
        val data = hashMapOf(
            "clubId" to clubId,
            "title" to event.title.trim(),
            "description" to event.description.trim(),
            "venue" to event.venue.trim(),
            "startTime" to event.startTime,
            "endTime" to event.endTime,
            "sessions" to sessionData(event),
            "capacity" to event.capacity,
            "bookedCount" to 0,
            "pointsRequested" to event.pointsRequested,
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
        try {
            val links = uploadPosters(clubId, eventDocument.id, posters, uploaded, "")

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
            for (file in files) {
                batch.set(eventDocument.collection("files").document(), fileData(file))
            }
            batch.commit().await()
            return eventDocument.id
        } catch (e: Exception) {
            print("Error: $e")
            deleteUploaded(uploaded)
            throw e
        }
    }

    /**
     * Turns an event's dates into what Firestore saves.
     *
     * @param event Details of the event.
     * @return One map per date, with its start and end time.
     */
    private fun sessionData(event: NewEvent): List<Map<String, Any>> {
        val sessions = mutableListOf<Map<String, Any>>()
        for ((startTime, endTime) in event.sessions) {
            val session = hashMapOf<String, Any>(
                "startTime" to startTime,
                "endTime" to endTime
            )
            sessions.add(session)
        }
        return sessions
    }

    /**
     * Turns a file into what Firestore saves.
     *
     * @param file The EPF or attachment.
     * @return The file's kind, name, type and base64 data.
     */
    private fun fileData(file: FileUpload): Map<String, Any> {
        return hashMapOf(
            "kind" to file.kind.name,
            "name" to file.name,
            "mimeType" to file.mimeType,
            "data" to file.data
        )
    }

    // How long Storage keeps retrying a poster before giving up, the default is minutes and the user waits
    private const val STORAGE_RETRY_MILLIS = 15_000L

    /**
     * Uploads the posters to Firebase Storage one at a time, in order, and collects their download links.
     *
     * If Storage can not be used (not set up, not allowed or no plan for it), the poster is kept as base64 text in
     * its own poster document instead, which the app can already show. Posters are kept under 600 KB, so it fits in
     * a Firestore document. Once Storage fails, the rest are kept as text without waiting again.
     *
     * @param clubId id of the club that holds the event.
     * @param eventId id of the event.
     * @param posters Posters to upload.
     * @param uploaded Filled with the Storage files uploaded, so they can be deleted if something fails later.
     * @param fileTag Start of the file name of each poster.
     * @return One link or base64 text per poster, in the same order.
     * @throws Exception If a poster's base64 text can not be read.
     */
    private suspend fun uploadPosters(
        clubId: String,
        eventId: String,
        posters: List<PosterUpload>,
        uploaded: MutableList<StorageReference>,
        fileTag: String
    ): List<String> {
        val links = mutableListOf<String>()
        var useStorage = true

        for (index in posters.indices) {
            val image = posters[index].image

            // A poster that is already a link was uploaded before, keep it as it is
            if (EventMedia.isLink(image)) {
                links.add(image.trim())
                continue
            }

            // Turn base64 back into bytes
            var bytes: ByteArray
            try {
                bytes = Base64.decode(image, Base64.DEFAULT)
            } catch (e: IllegalArgumentException) {
                print("Error: $e")
                throw Exception("Could not read poster " + (index + 1))
            }

            // Storage already failed for an earlier poster, so keep this one as text
            if (!useStorage) {
                links.add(image)
                continue
            }

            // Upload, then get the link
            try {
                val storage = FirebaseStorage.getInstance()
                storage.maxUploadRetryTimeMillis = STORAGE_RETRY_MILLIS
                val reference = storage.reference.child("posters/$clubId/$eventId/$fileTag$index.jpg")
                val metadata = StorageMetadata.Builder().setContentType("image/jpeg").build()
                reference.putBytes(bytes, metadata).await()
                uploaded.add(reference)
                val link = reference.downloadUrl.await()
                links.add(link.toString())
            } catch (e: Exception) {
                print("Error: $e")
                links.add(image)
                useStorage = false
            }
        }
        return links
    }

    /**
     * Deletes posters already uploaded to Firebase Storage, used when saving an event fails.
     *
     * A file that can not be deleted is skipped, it is not worth an error.
     *
     * @param uploaded Storage files to delete.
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
     * Loads every event of one club, whatever its status, soonest first.
     *
     * @param clubId id of the club.
     * @return The club's events.
     * @throws Exception If the Firestore request fails.
     */
    suspend fun getClubEvents(clubId: String): List<Event> {
        val snapshot = db.collection(EVENTS)
            .whereEqualTo("clubId", clubId)
            .get()
            .await()
        return toEvents(snapshot.documents)
    }

    /**
     * Loads only APPROVED events, soonest first, for pages students see.
     *
     * @return The approved events.
     * @throws Exception If the Firestore request fails.
     */
    suspend fun getApprovedEvents(): List<Event> {
        val snapshot = db.collection(EVENTS)
            .whereEqualTo("status", EventStatus.APPROVED.name)
            .get()
            .await()
        return toEvents(snapshot.documents)
    }

    /**
     * Saves the club's changes to a draft or pending event, with its posters and files replaced by the ones given.
     *
     * DRAFT keeps it a draft and only needs a title. PENDING needs every detail and the EPF, so it also sends a
     * draft for approval. It only works while the event is still a draft or pending.
     *
     * @param eventId id of the event.
     * @param clubId id of the club that holds the event.
     * @param event New details of the event.
     * @param posters Posters of the event, which replace the old ones.
     * @param files EPF and attachments of the event, which replace the old ones.
     * @param status Status to save the event as, DRAFT or PENDING.
     * @return id of the event.
     * @throws Exception If a detail is wrong, the event can no longer be edited, nobody is logged in or the save fails.
     */
    suspend fun saveChanges(
        eventId: String,
        clubId: String,
        event: NewEvent,
        posters: List<PosterUpload>,
        files: List<FileUpload>,
        status: EventStatus
    ): String {
        // Check the details for what the event is being saved as
        if (status == EventStatus.DRAFT) {
            val draftErrors = EventRules.validateDraft(event)
            for (message in draftErrors.values) {
                throw Exception(message)
            }
        } else if (status == EventStatus.PENDING) {
            val errors = EventRules.validate(event)
            for (message in errors.values) {
                throw Exception(message)
            }
            if (!EventRules.hasEpf(files)) {
                throw Exception("Upload the EPF")
            }
        } else {
            throw Exception("An event can only be saved as a draft or sent for approval")
        }

        requireLogin()
        writeChanges(eventId, clubId, event, posters, files, status)
        return eventId
    }

    /**
     * Replaces the event's details, posters and files, once the user is known to be logged in.
     *
     * @param eventId id of the event.
     * @param clubId id of the club that holds the event.
     * @param event New details of the event.
     * @param posters Posters of the event, which replace the old ones.
     * @param files EPF and attachments of the event, which replace the old ones.
     * @param status Status to save the event as, DRAFT or PENDING.
     * @throws Exception If the event can no longer be edited or the save fails. New posters uploaded are deleted again.
     */
    private suspend fun writeChanges(
        eventId: String,
        clubId: String,
        event: NewEvent,
        posters: List<PosterUpload>,
        files: List<FileUpload>,
        status: EventStatus
    ) {
        val eventDocument = db.collection(EVENTS).document(eventId)
        val postersCollection = eventDocument.collection("posters")
        val filesCollection = eventDocument.collection("files")

        // Load the old posters and files, they are replaced by the new ones
        val oldPosters = postersCollection.get().await()
        val oldFiles = filesCollection.get().await()

        // New posters get their own file names, so a poster that is kept is never overwritten
        val fileTag = System.currentTimeMillis().toString() + "_"
        val uploaded = mutableListOf<StorageReference>()
        try {
            val links = uploadPosters(clubId, eventId, posters, uploaded, fileTag)

            val changes = hashMapOf(
                "title" to event.title.trim(),
                "description" to event.description.trim(),
                "venue" to event.venue.trim(),
                "startTime" to event.startTime,
                "endTime" to event.endTime,
                "sessions" to sessionData(event),
                "capacity" to event.capacity,
                "pointsRequested" to event.pointsRequested,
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
                for (file in files) {
                    tx.set(filesCollection.document(), fileData(file))
                }
                null
            }.await()

            deleteUnusedPosters(oldPosters.documents, links)
        } catch (e: Exception) {
            print("Error: $e")
            deleteUploaded(uploaded)
            throw e
        }
    }

    /**
     * Deletes the Storage files of posters that were removed from the event.
     *
     * A file that can not be deleted is skipped, it is not worth an error.
     *
     * @param oldPosters Poster documents before the change.
     * @param keptLinks Poster links that are still in use.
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
     * Counts one view of the event, when a student opens it.
     *
     * If it can not be saved nothing is shown, a missed view is not worth an error.
     *
     * @param eventId id of the event.
     */
    fun recordView(eventId: String) {
        db.collection(EVENTS).document(eventId)
            .update("views", FieldValue.increment(1))
            .addOnFailureListener { e ->
                print("Error: $e")
            }
    }

    /**
     * Sends a denied event back for approval as it is, as PENDING. The admin's old comment is cleared.
     *
     * @param eventId id of the event.
     * @throws Exception If nobody is logged in, the event is not denied or the save fails.
     */
    suspend fun resubmit(eventId: String) {
        requireLogin()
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
        }.await()
    }

    /**
     * Deletes a draft with its posters and files.
     *
     * Only a draft can be deleted, any other event can only be cancelled.
     *
     * @param eventId id of the draft.
     * @throws Exception If the event is not a draft or the delete fails.
     */
    suspend fun deleteDraft(eventId: String) {
        val eventDocument = db.collection(EVENTS).document(eventId)

        // Deleting the event does not delete its posters and files, so they are loaded to delete too
        val posters = eventDocument.collection("posters").get().await()
        val files = eventDocument.collection("files").get().await()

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
        }.await()

        deleteUnusedPosters(posters.documents, emptyList())
    }

    /**
     * Loads an event's files, the EPF and its attachments.
     *
     * @param eventId id of the event.
     * @return The event's files. A file missing a part is skipped.
     * @throws Exception If the Firestore request fails.
     */
    suspend fun getFiles(eventId: String): List<FileUpload> {
        val snapshot = db.collection(EVENTS).document(eventId).collection("files")
            .get()
            .await()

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
        return files
    }

    /**
     * Changes an event's details, only while it is still a draft or pending.
     *
     * @param eventId id of the event.
     * @param event New details of the event.
     * @throws Exception If a detail is wrong, the event can no longer be edited or the save fails.
     */
    suspend fun updateEvent(eventId: String, event: NewEvent) {
        // Check the details
        val errors = EventRules.validate(event)
        for (message in errors.values) {
            throw Exception(message)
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
                    "sessions" to sessionData(event),
                    "capacity" to event.capacity,
                    "pointsRequested" to event.pointsRequested,
                    "targetParticipants" to event.targetParticipants,
                    "category" to event.category,
                    "activityType" to event.activityType
                )
            )
            null
        }.await()
    }

    /**
     * Cancels an event. This is the only change allowed after approval.
     *
     * @param eventId id of the event.
     * @throws Exception If the status does not allow it, the event is already over or the save fails.
     */
    suspend fun cancelEvent(eventId: String) {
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
        }.await()
    }

    /**
     * Loads the events with these ids, up to 30 per Firestore query. Missing events are skipped.
     *
     * @param eventIds Ids of the events to load.
     * @return The events found.
     * @throws Exception If a Firestore request fails.
     */
    suspend fun getEventsByIds(eventIds: List<String>): List<Event> {
        val events = mutableListOf<Event>()
        if (eventIds.isEmpty()) {
            return events
        }

        // Split into groups of 30, the most one query can ask for
        for (group in eventIds.chunked(30)) {
            val snapshot = db.collection(EVENTS)
                .whereIn(FieldPath.documentId(), group)
                .get()
                .await()
            for (doc in snapshot.documents) {
                val event = toEvent(doc)
                if (event != null) {
                    events.add(event)
                }
            }
        }
        return events
    }

    /**
     * Loads all of an event's posters, in the order they were added.
     *
     * @param eventId id of the event.
     * @return The event's posters.
     * @throws Exception If the Firestore request fails.
     */
    suspend fun getPosters(eventId: String): List<PosterUpload> {
        val snapshot = db.collection(EVENTS).document(eventId).collection("posters")
            .orderBy("order")
            .get()
            .await()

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
        return posters
    }

    /**
     * Loads an event's first poster, as a Storage link or older base64 text.
     *
     * @param eventId id of the event.
     * @return The first poster, or null if there is none.
     * @throws Exception If the Firestore request fails.
     */
    suspend fun getFirstPoster(eventId: String): PosterUpload? {
        val doc = db.collection(EVENTS).document(eventId).collection("posters").document("0")
            .get()
            .await()

        val image = doc.getString("image") ?: return null
        var alternativeText = doc.getString("alternativeText")
        if (alternativeText == null) {
            alternativeText = ""
        }
        return PosterUpload(image, alternativeText)
    }

    /**
     * Reads an event's status.
     *
     * @param doc Event document from Firestore.
     * @return The status of the event.
     * @throws IllegalStateException If the event is missing or the status is invalid.
     */
    private fun readStatus(doc: DocumentSnapshot): EventStatus {
        if (!doc.exists()) throw IllegalStateException("Event not found")
        return EventStatus.entries.firstOrNull { it.name == doc.getString("status") }
            ?: throw IllegalStateException("Event has an invalid status")
    }

    /**
     * Turns a Firestore document into an Event object with its id filled in.
     *
     * @param doc Event document from Firestore.
     * @return The event, or null if the document can not be read as one.
     */
    private fun toEvent(doc: DocumentSnapshot): Event? =
        doc.toObject(Event::class.java)?.copy(id = doc.id)

    /**
     * Turns event documents into Event objects, skipping any that can not be read, soonest first.
     *
     * @param docs Event documents from Firestore.
     * @return The events, sorted by start time.
     */
    private fun toEvents(docs: List<DocumentSnapshot>): List<Event> {
        val events = mutableListOf<Event>()
        for (doc in docs) {
            val event = toEvent(doc)
            if (event != null) {
                events.add(event)
            }
        }
        return events.sortedBy { event -> event.startTime }
    }
}
