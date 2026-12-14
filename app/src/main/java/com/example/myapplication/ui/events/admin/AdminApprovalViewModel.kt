package com.example.myapplication.ui.events.admin

import com.example.myapplication.events.properties.EventStatus
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.myapplication.events.AdminEventManager
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventReview

/**
 * What the approval pages show.
 *
 * @property checking True while finding out whether this user is an admin.
 * @property isAdmin True once the server confirmed the user is an admin.
 * @property loading True while the events are being loaded.
 * @property events The pending, approved and rejected events.
 * @property busyEventId The event being approved or rejected right now, or null.
 * @property message What happened last, or null.
 * @property messageIsError True if the message is an error, shown in red.
 * @property reason The comment typed on the open event.
 * @property reasonError What is wrong with the comment, or null.
 */
data class AdminApprovalUiState(
    val checking: Boolean = true,
    val isAdmin: Boolean = false,
    val loading: Boolean = false,
    val events: List<Event> = emptyList(),
    val busyEventId: String? = null,
    val message: String? = null,
    val messageIsError: Boolean = false,
    val reason: String = "",
    val reasonError: String? = null
)

/**
 * Keeps the state of the approval pages: checking the user is an admin, loading the events, and approving or
 * rejecting them. The four Firebase calls are passed in, so the unit tests can use fakes instead of Firebase.
 *
 * @param checkAdminCall Checks whether the user is an admin, AdminEventManager.isAdmin in the app.
 * @param loadEventsCall Loads the events to review, AdminEventManager.getReviewEvents in the app.
 * @param approveCall Approves an event with a comment, AdminEventManager.approveEvent in the app.
 * @param rejectCall Rejects an event with a reason, AdminEventManager.rejectEvent in the app.
 */
class AdminApprovalViewModel(
    private val checkAdminCall: ((Boolean, String?) -> Unit) -> Unit = AdminEventManager::isAdmin,
    private val loadEventsCall: ((List<Event>, String?) -> Unit) -> Unit = AdminEventManager::getReviewEvents,
    private val approveCall: (String, String, (Boolean, String?) -> Unit) -> Unit = AdminEventManager::approveEvent,
    private val rejectCall: (String, String, (Boolean, String?) -> Unit) -> Unit = AdminEventManager::rejectEvent
) : ViewModel() {

    var ui by mutableStateOf(AdminApprovalUiState())
        private set

    private var started = false

    /**
     * Checks the user is an admin and, if they are, loads the events. Only the first call does anything, so it
     * can be called each time the page opens.
     */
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

    /**
     * Loads the events again. If loading fails, the old list is kept and the error is shown.
     */
    fun refresh() {
        ui = ui.copy(loading = true, message = null)
        loadEventsCall { events, error ->
            ui = if (error == null) {
                ui.copy(loading = false, events = events)
            } else {
                ui.copy(loading = false, message = error, messageIsError = true)
            }
        }
    }

    /**
     * Shows a newer list of events from the database. The message stays, so "Approved ..." is not cleared by the
     * change it caused.
     *
     * @param events The events to show.
     */
    fun show(events: List<Event>) {
        if (ui.isAdmin) ui = ui.copy(loading = false, events = events)
    }

    /**
     * Approves an event with the typed comment, which is optional. Does nothing while another decision is saving.
     *
     * @param event The event to approve.
     */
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

    /**
     * Rejects an event with the typed comment, which is required so the club knows what to fix. If saving fails,
     * the comment is kept so the admin can try again.
     *
     * @param event The event to reject.
     */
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
                ui.copy(busyEventId = null, message = error ?: "Could not reject the event", messageIsError = true)
            }
        }
    }

    /**
     * Moves a decided event to its new row with its comment, and empties the comment box.
     *
     * @param event The event that was decided.
     * @param status Its new status.
     * @param comment The comment saved with it, or blank for none.
     * @param message What to show, for example Approved "Hackathon".
     * @return The new state.
     */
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

    /**
     * Saves what is typed in the comment box, and clears its error.
     *
     * @param text The comment so far.
     */
    fun onReasonChange(text: String) {
        ui = ui.copy(reason = text, reasonError = null)
    }

    /**
     * Starts each opened event with an empty comment and no earlier message.
     */
    fun open() {
        ui = ui.copy(reason = "", reasonError = null, message = null)
    }
}
