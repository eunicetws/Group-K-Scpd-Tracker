package com.example.myapplication.ui.admin

import com.example.myapplication.events.properties.EventStatus
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.myapplication.events.AdminEventManager
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventReview

data class AdminApprovalUiState(
    val checking: Boolean = true,            // still finding out whether this user is an admin
    val isAdmin: Boolean = false,
    val loading: Boolean = false,
    val events: List<Event> = emptyList(),   // pending, approved and rejected events
    val busyEventId: String? = null,         // the event being approved or rejected right now
    val message: String? = null,
    val messageIsError: Boolean = false,
    val reason: String = "",                 // the comment typed on the open event
    val reasonError: String? = null
)

// The four Firebase calls are passed in, so a unit test can use fakes instead of Firebase.
class AdminApprovalViewModel(
    private val checkAdminCall: ((Boolean, String?) -> Unit) -> Unit = AdminEventManager::isAdmin,
    private val loadEventsCall: ((List<Event>, String?) -> Unit) -> Unit = AdminEventManager::getReviewEvents,
    private val approveCall: (String, String, (Boolean, String?) -> Unit) -> Unit = AdminEventManager::approveEvent,
    private val rejectCall: (String, String, (Boolean, String?) -> Unit) -> Unit = AdminEventManager::rejectEvent
) : ViewModel() {

    var ui by mutableStateOf(AdminApprovalUiState())
        private set

    private var started = false

    // Called once when the screen opens.
    fun start() {
        if (started) return
        started = true
        checkAdminCall { admin, error ->
            if (admin) {
                ui = ui.copy(checking = false, isAdmin = true)
                refresh()
            } else {
                ui = ui.copy(
                    checking = false,
                    isAdmin = false,
                    message = error ?: "This screen is only for admins.",
                    messageIsError = true
                )
            }
        }
    }

    fun refresh() {
        ui = ui.copy(loading = true, message = null)
        loadEventsCall { events, error ->
            ui = if (error == null) {
                ui.copy(loading = false, events = events)
            } else {
                ui.copy(loading = false, message = error, messageIsError = true)   // keep the old list
            }
        }
    }

    // A newer list from the database. The message stays, so "Approved ..." is not wiped by its own change
    fun show(events: List<Event>) {
        if (ui.isAdmin) ui = ui.copy(loading = false, events = events)
    }

    fun approve(event: Event) {
        if (!ui.isAdmin || ui.busyEventId != null) return
        val comment = ui.reason.trim()
        if (comment.length > EventReview.MAX_REASON_LENGTH) {
            ui = ui.copy(reasonError = "Keep the comment under ${EventReview.MAX_REASON_LENGTH} characters")
            return
        }
        ui = ui.copy(busyEventId = event.id, message = null)
        approveCall(event.id, comment) { ok, error ->
            ui = if (ok) {
                decided(event, EventStatus.APPROVED, comment, "Approved \"${event.title}\"")
            } else {
                ui.copy(busyEventId = null, message = error ?: "Could not approve the event", messageIsError = true)
            }
        }
    }

    // Rejecting needs a comment, so the club knows what to fix
    fun reject(event: Event) {
        if (!ui.isAdmin || ui.busyEventId != null) return
        val problem = EventReview.validateRejectionReason(ui.reason)
        if (problem != null) {
            ui = ui.copy(reasonError = problem)
            return
        }
        val comment = ui.reason.trim()
        ui = ui.copy(busyEventId = event.id, message = null)
        rejectCall(event.id, comment) { ok, error ->
            ui = if (ok) {
                decided(event, EventStatus.REJECTED, comment, "Rejected \"${event.title}\"")
            } else {
                // the comment stays so the admin can try again
                ui.copy(busyEventId = null, message = error ?: "Could not reject the event", messageIsError = true)
            }
        }
    }

    // The event moves to its new row with the comment, and the box is emptied
    private fun decided(event: Event, status: EventStatus, comment: String, message: String) = ui.copy(
        busyEventId = null,
        events = ui.events.map {
            if (it.id == event.id) it.copy(status = status, rejectionReason = comment.ifEmpty { null }) else it
        },
        reason = "",
        reasonError = null,
        message = message,
        messageIsError = false
    )

    fun onReasonChange(text: String) {
        ui = ui.copy(reason = text, reasonError = null)
    }

    // Each event starts with an empty comment and no earlier message
    fun open() {
        ui = ui.copy(reason = "", reasonError = null, message = null)
    }
}
