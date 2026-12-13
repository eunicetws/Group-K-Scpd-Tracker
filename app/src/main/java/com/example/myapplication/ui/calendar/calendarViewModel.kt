package com.example.myapplication.ui.calendar

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.calendar.CalendarRules
import com.example.myapplication.clubs.ClubManager
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.ParticipantsManager
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.login.authentication.AuthManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Holds what a calendar shows: a student's signed up events or a club's events, and the posters of tapped events.
 * The Firebase work is in ParticipationManager, EventManager and ClubManager.
 */
class CalendarViewModel : ViewModel() {

    private val _events = MutableStateFlow<List<Event>>(emptyList())
    val events: StateFlow<List<Event>> = _events

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    // eventId -> its first poster. an event with no poster is stored as null
    private val _posters = MutableStateFlow<Map<String, PosterUpload?>>(emptyMap())
    val posters: StateFlow<Map<String, PosterUpload?>> = _posters

    // Stops the listener that is running
    private var stopListening: () -> Unit = {}

    /**
     * Loads the approved events the student signed up for. Call it when the Calendar tab opens. The calendar also
     * updates by itself when a sign-up is added or removed.
     */
    fun load() {
        stopListening()

        val uid = AuthManager.currentUserId()
        if (uid == null) {
            _events.value = emptyList()
            _error.value = "Please log in first"
            _isLoading.value = false
            return
        }

        _isLoading.value = true
        stopListening = ParticipantsManager.listenToSignUpEventIds(uid) { eventIds, error ->
            if (error != null) {
                _error.value = error
                _isLoading.value = false
            } else {
                _error.value = null
                fetchEvents(eventIds)
            }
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
        stopListening()

        if (clubId == null) {
            _events.value = emptyList()
            _error.value = "No club selected"
            _isLoading.value = false
            return
        }

        _isLoading.value = true
        stopListening = ClubManager.listenToClubEvents(clubId) { clubEvents, error ->
            if (error != null) {
                _error.value = error
            } else {
                _error.value = null
                _events.value = clubEvents
            }
            _isLoading.value = false
        }
    }

    /**
     * Loads the signed up events, keeping only the approved ones, soonest first.
     *
     * @param eventIds Ids of the events the student signed up for.
     */
    private fun fetchEvents(eventIds: List<String>) {
        if (eventIds.isEmpty()) {
            _events.value = emptyList()
            _isLoading.value = false
            return
        }

        viewModelScope.launch {
            try {
                val loaded = EventManager.getEventsByIds(eventIds)
                _events.value = CalendarRules.approvedSoonestFirst(loaded)
            } catch (e: Exception) {
                Log.w(TAG, "Could not load events: ${e.message}")
                _error.value = e.message
            }
            _isLoading.value = false
        }
    }

    /**
     * Loads the first poster of an event, once. Call it when an event is tapped.
     *
     * @param eventId Id of the event.
     */
    fun loadPoster(eventId: String) {
        if (_posters.value.containsKey(eventId)) return

        viewModelScope.launch {
            var poster: PosterUpload? = null
            try {
                poster = EventManager.getFirstPoster(eventId)
            } catch (e: Exception) {
                Log.w(TAG, "Could not load poster for $eventId: ${e.message}")
            }
            _posters.value += (eventId to poster)
        }
    }

    /** Stops listening when the calendar is thrown away. */
    override fun onCleared() {
        stopListening()
        super.onCleared()
    }

    private companion object {
        const val TAG = "CalendarViewModel"
    }
}
