package com.example.myapplication.ui.calendar

import android.util.Log
import androidx.lifecycle.ViewModel
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.PosterUpload
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

// personal calendar shows only the events the logged-in student has registered for
// posters are loaded one at a time, when the student taps an event
class CalendarViewModel : ViewModel() {

    private val db = FirebaseFirestore.getInstance()

    private val _events = MutableStateFlow<List<Event>>(emptyList())
    val events: StateFlow<List<Event>> = _events

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    // eventId -> its first poster. an event with no poster is stored as null
    private val _posters = MutableStateFlow<Map<String, PosterUpload?>>(emptyMap())
    val posters: StateFlow<Map<String, PosterUpload?>> = _posters

    private var listener: ListenerRegistration? = null

    // call when the calendar tab opens. It also updates by itself when a participation is added or removed
    fun load() {
        listener?.remove()

        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            _events.value = emptyList()
            _error.value = "Please log in first"
            _isLoading.value = false
            return
        }

        _isLoading.value = true
        listener = db.collection("participations")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    _error.value = e.message
                    _isLoading.value = false
                    return@addSnapshotListener
                }
                _error.value = null
                // The event ID is a field, and also the part of the document ID before the underscore
                val eventIds = snapshot?.documents
                    ?.mapNotNull { it.getString("eventId") ?: it.id.substringBefore("_") }
                    ?.distinct()
                    .orEmpty()
                fetchEvents(eventIds)
            }
    }

    /**
     * Loads the approved events of a club for the club's calendar.
     *
     * The calendar also updates by itself when one of the club's events changes.
     *
     * @param clubId Club the committee member is acting for, or null if no club is selected.
     */
    fun loadClub(clubId: String?) {
        listener?.remove()

        if (clubId == null) {
            _events.value = emptyList()
            _error.value = "No club selected"
            _isLoading.value = false
            return
        }

        _isLoading.value = true

        listener = db.collection("events")
            .whereEqualTo("clubId", clubId)
            .addSnapshotListener { snapshot, e ->

                if (e != null) {
                    _error.value = e.message
                    _isLoading.value = false
                    return@addSnapshotListener
                }

                _error.value = null

                _events.value = snapshot?.documents
                    ?.mapNotNull { doc ->
                        try {
                            doc.toObject(Event::class.java)
                                ?.takeIf { it.status == EventStatus.APPROVED }
                                ?.copy(id = doc.id)
                        } catch (ex: Exception) {
                            Log.w(TAG, "Could not read event ${doc.id}: ${ex.message}")
                            null
                        }
                    }
                    ?.sortedBy { it.startTime }
                    ?: emptyList()

                _isLoading.value = false
            }
    }

    // firestore lets at most 30 IDs in one "whereIn" query, so load in chunks.
    private fun fetchEvents(eventIds: List<String>) {
        if (eventIds.isEmpty()) {
            _events.value = emptyList()
            _isLoading.value = false
            return
        }

        val chunks = eventIds.chunked(30)
        val loaded = mutableListOf<Event>()
        var remaining = chunks.size

        fun chunkDone() {
            remaining -= 1
            if (remaining == 0) {
                _events.value = loaded
                    .filter { it.status == EventStatus.APPROVED }
                    .sortedBy { it.startTime }
                _isLoading.value = false
            }
        }

        for (chunk in chunks) {
            db.collection("events")
                .whereIn(FieldPath.documentId(), chunk)
                .get()
                .addOnSuccessListener { snapshot ->
                    for (doc in snapshot.documents) {
                        try {
                            val event = doc.toObject(Event::class.java)?.copy(id = doc.id)
                            if (event != null) loaded.add(event)
                        } catch (ex: Exception) {
                            Log.w(TAG, "Could not read event ${doc.id}: ${ex.message}")
                        }
                    }
                    chunkDone()
                }
                .addOnFailureListener { e ->
                    _error.value = e.message
                    chunkDone()
                }
        }
    }

    // loads the first poster of an event (events/{eventId}/posters, lowest "order" first).
    // called when an event is tapped
    fun loadPoster(eventId: String) {
        if (_posters.value.containsKey(eventId)) return

        db.collection("events").document(eventId)
            .collection("posters")
            .limit(1)
            .get()
            .addOnSuccessListener { snapshot ->
                val doc = snapshot.documents.firstOrNull()
                val image = doc?.getString("image")
                val poster = if (image.isNullOrBlank()) {
                    null
                } else {
                    PosterUpload(image, doc?.getString("alternativeText") ?: "")
                }
                _posters.value += (eventId to poster)
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Could not load poster for $eventId: ${e.message}")
                _posters.value += (eventId to null)
            }
    }

    override fun onCleared() {
        listener?.remove()
        super.onCleared()
    }

    private companion object {
        const val TAG = "CalendarViewModel"
    }
}