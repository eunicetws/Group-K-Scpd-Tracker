package com.example.myapplication.clubs

import com.example.myapplication.Filter
import com.example.myapplication.events.properties.withSessionDates
import com.example.myapplication.clubs.properties.Club
import com.example.myapplication.clubs.properties.ClubRules
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventStatus
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import com.example.myapplication.login.authentication.AuthManager

/**
 * Everything about clubs that talks to Firebase: reading the clubs, listening for changes and saving
 * the details a committee member edits. The pages call this instead of using Firebase themselves.
 *
 * @property CLUBS Name of the Firestore collection that holds the clubs.
 * @property EVENTS Name of the Firestore collection that holds the events.
 */
object ClubManager {

    private const val CLUBS = "clubs"
    private const val EVENTS = "events"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    /**
     * Listens to the active clubs only, for the students' clubs list, so a club the admin makes inactive
     * disappears from it straight away. A club counts as active only when its isActive field is true.
     * They are sorted by name here rather than by Firestore, which would need an extra index for the filter.
     *
     * @param onChange Called with the active clubs sorted by name and null, or an empty list and the error message.
     * @return A function that stops listening, call it when the page is closed.
     */
    fun listenToActiveClubs(onChange: (List<Club>, String?) -> Unit): () -> Unit {
        val listener = db.collection(CLUBS)
            .whereEqualTo("isActive", true)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    print("Error: $e")
                    onChange(emptyList(), e.message)
                    return@addSnapshotListener
                }
                var clubs = emptyList<Club>()
                if (snapshot != null) {
                    clubs = Filter.sortByText(snapshot.toObjects(Club::class.java), true) { club -> club.name }
                }
                onChange(clubs, null)
            }
        return { listener.remove() }
    }

    /**
     * Listens to every club, so the clubs list updates when a club changes.
     *
     * @param onChange Called with the clubs sorted by name and null, or an empty list and the error message.
     * @return A function that stops listening, call it when the page is closed.
     */
    fun listenToClubs(onChange: (List<Club>, String?) -> Unit): () -> Unit {
        val listener = db.collection(CLUBS)
            .orderBy("name")
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    print("Error: $e")
                    onChange(emptyList(), e.message)
                    return@addSnapshotListener
                }
                var clubs = emptyList<Club>()
                if (snapshot != null) {
                    clubs = snapshot.toObjects(Club::class.java)
                }
                onChange(clubs, null)
            }
        return { listener.remove() }
    }

    /**
     * Listens to one club, so its page shows the saved details straight after they are edited.
     *
     * @param clubId id of the club.
     * @param onChange Called with the club (null if it is not found) and null, or null and the error message.
     * @return A function that stops listening.
     */
    fun listenToClub(clubId: String, onChange: (Club?, String?) -> Unit): () -> Unit {
        val listener = db.collection(CLUBS).document(clubId)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    print("Error: $e")
                    onChange(null, e.message)
                    return@addSnapshotListener
                }
                onChange(snapshot?.toObject(Club::class.java), null)
            }
        return { listener.remove() }
    }

    /**
     * Listens to the approved events of one club.
     * Pending, denied and cancelled events are left out, and an event that can not be read is skipped.
     *
     * @param clubId id of the club.
     * @param onChange Called with the events soonest first and null, or an empty list and the error message.
     * @return A function that stops listening.
     */
    fun listenToClubEvents(clubId: String, onChange: (List<Event>, String?) -> Unit): () -> Unit {
        val listener = db.collection(EVENTS)
            .whereEqualTo("clubId", clubId)
            .whereEqualTo("status", EventStatus.APPROVED.name)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    print("Error: $e")
                    onChange(emptyList(), e.message)
                    return@addSnapshotListener
                }
                val events = mutableListOf<Event>()
                if (snapshot != null) {
                    for (doc in snapshot.documents) {
                        // An event that cannot be read is skipped, so one bad event does not break the page
                        try {
                            val event = doc.toObject(Event::class.java)
                            if (event != null) {
                                events.add(event.copy(id = doc.id).withSessionDates())
                            }
                        } catch (readError: Exception) {
                            print("Error: $readError")
                        }
                    }
                }
                events.sortBy { event -> event.startTime }
                onChange(events, null)
            }
        return { listener.remove() }
    }

    /**
     * Reads one club once.
     *
     * @param clubId Id of the club.
     * @return The club, or null if it is not found.
     * @throws Exception If the Firestore request fails.
     */
    suspend fun getClub(clubId: String): Club? {
        val doc = db.collection(CLUBS).document(clubId).get().await()
        return doc.toObject(Club::class.java)
    }

    /**
     * Reads every club once, for showing club names and logos next to events.
     *
     * @return Every club by its id.
     * @throws Exception If the Firestore request fails.
     */
    suspend fun getAllClubs(): Map<String, Club> {
        val snapshot = db.collection(CLUBS).get().await()
        val clubs = mutableMapOf<String, Club>()
        for (doc in snapshot.documents) {
            val club = doc.toObject(Club::class.java)
            if (club != null) {
                clubs[doc.id] = club
            }
        }
        return clubs
    }

    /**
     * Saves the description and the club image that the president edited on the club edit page.
     * They are checked with ClubRules.detailsError first, and nothing is saved if they are not allowed.
     *
     * @param clubId Id of the club.
     * @param description The new description.
     * @param logoUrl The club image as base64 text, a web link for older clubs, or blank for no image.
     * @throws Exception With the message to show, if the details are not allowed or the save fails.
     */
    suspend fun updateDetails(clubId: String, description: String, logoUrl: String) {
        val error = ClubRules.detailsError(description, logoUrl)
        if (error != null) {
            throw Exception(error)
        }
        // Only the club's president may change the details, even if another page reaches this function
        val uid = AuthManager.currentUserId()
        if (uid == null || !MembershipManager.isPresidentOf(uid, clubId)) {
            throw Exception("Only the president can edit the club details")
        }
        val changes = hashMapOf<String, Any>(
            "description" to description.trim(),
            "logoUrl" to logoUrl.trim()
        )
        db.collection(CLUBS).document(clubId).update(changes).await()
    }
}
