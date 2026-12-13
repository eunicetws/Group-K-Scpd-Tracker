package com.example.myapplication.ui.admin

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
    val events: List<Event> = emptyList(),   // the pending events
    val busyEventId: String? = null,         // the event being approved or rejected right now
    val message: String? = null,
    val messageIsError: Boolean = false,
    val rejecting: Event? = null,            // the event whose "reason" dialog is open
    val reason: String = "",
    val reasonError: String? = null
)

// The four Firebase calls are passed in, so a unit test can use fakes instead of Firebase.
class AdminApprovalViewModel(
    private val checkAdminCall: ((Boolean, String?) -> Unit) -> Unit = AdminEventManager::isAdmin,
    private val loadPendingCall: ((List<Event>, String?) -> Unit) -> Unit = AdminEventManager::getPendingEvents,
    private val approveCall: (String, (Boolean, String?) -> Unit) -> Unit = AdminEventManager::approveEvent,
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
        loadPendingCall { events, error ->
            ui = if (error == null) {
                ui.copy(loading = false, events = events)
            } else {
                ui.copy(loading = false, message = error, messageIsError = true)   // keep the old list
            }
        }
    }

    fun approve(event: Event) {
        if (!ui.isAdmin || ui.busyEventId != null) return
        ui = ui.copy(busyEventId = event.id, message = null)
        approveCall(event.id) { ok, error ->
            ui = if (ok) {
                ui.copy(
                    busyEventId = null,
                    events = ui.events.filterNot { it.id == event.id },
                    message = "Approved \"${event.title}\"",
                    messageIsError = false
                )
            } else {
                ui.copy(busyEventId = null, message = error ?: "Could not approve the event", messageIsError = true)
            }
        }
    }

    fun startReject(event: Event) {
        if (!ui.isAdmin || ui.busyEventId != null) return
        ui = ui.copy(rejecting = event, reason = "", reasonError = null, message = null)
    }

    fun onReasonChange(text: String) {
        ui = ui.copy(reason = text, reasonError = null)
    }

    fun cancelReject() {
        if (ui.busyEventId != null) return
        ui = ui.copy(rejecting = null, reason = "", reasonError = null)
    }

    fun confirmReject() {
        val event = ui.rejecting ?: return
        if (ui.busyEventId != null) return

        val problem = EventReview.validateRejectionReason(ui.reason)
        if (problem != null) {
            ui = ui.copy(reasonError = problem)
            return
        }

        ui = ui.copy(busyEventId = event.id)
        rejectCall(event.id, ui.reason.trim()) { ok, error ->
            ui = if (ok) {
                ui.copy(
                    busyEventId = null,
                    events = ui.events.filterNot { it.id == event.id },
                    rejecting = null,
                    reason = "",
                    reasonError = null,
                    message = "Rejected \"${event.title}\"",
                    messageIsError = false
                )
            } else {
                // keep the dialog open so the admin can try again
                ui.copy(busyEventId = null, reasonError = error ?: "Could not reject the event")
            }
        }
    }
}
