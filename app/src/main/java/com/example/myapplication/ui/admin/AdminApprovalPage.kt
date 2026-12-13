package com.example.myapplication.ui.admin

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventReview
import java.util.Date

// Stateful wrapper: owns the ViewModel. Use this one in the app.
@Composable
fun AdminApprovalScreen(vm: AdminApprovalViewModel = viewModel()) {
    LaunchedEffect(Unit) { vm.start() }
    AdminApprovalPage(
        state = vm.ui,
        onRefresh = vm::refresh,
        onApprove = vm::approve,
        onReject = vm::startReject,
        onReasonChange = vm::onReasonChange,
        onConfirmReject = vm::confirmReject,
        onCancelReject = vm::cancelReject
    )
}

// Stateless: only draws what it is given, so it is easy to preview and test.
@Composable
fun AdminApprovalPage(
    state: AdminApprovalUiState,
    onRefresh: () -> Unit,
    onApprove: (Event) -> Unit,
    onReject: (Event) -> Unit,
    onReasonChange: (String) -> Unit,
    onConfirmReject: () -> Unit,
    onCancelReject: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Event approvals", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))

        when {
            state.checking -> CircularProgressIndicator()

            !state.isAdmin -> Text(
                state.message ?: "This screen is only for admins.",
                color = MaterialTheme.colorScheme.error
            )

            else -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${state.events.size} waiting", Modifier.weight(1f))
                    OutlinedButton(onClick = onRefresh, enabled = !state.loading) {
                        Text(if (state.loading) "Loading..." else "Refresh")
                    }
                }
                state.message?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        it,
                        color = if (state.messageIsError) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(8.dp))

                if (state.events.isEmpty() && !state.loading) {
                    Text("No events are waiting for approval.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.events, key = { it.id }) { event ->
                            EventReviewCard(
                                event = event,
                                busy = state.busyEventId == event.id,
                                anyBusy = state.busyEventId != null,
                                onApprove = { onApprove(event) },
                                onReject = { onReject(event) }
                            )
                        }
                    }
                }
            }
        }
    }

    state.rejecting?.let { event ->
        val busy = state.busyEventId != null
        AlertDialog(
            onDismissRequest = onCancelReject,
            title = { Text("Reject \"${event.title}\"") },
            text = {
                OutlinedTextField(
                    value = state.reason,
                    onValueChange = onReasonChange,
                    label = { Text("Reason (shown to the club)") },
                    isError = state.reasonError != null,
                    supportingText = {
                        Text(state.reasonError ?: "${state.reason.length}/${EventReview.MAX_REASON_LENGTH}")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = onConfirmReject, enabled = !busy) { Text(if (busy) "Rejecting..." else "Reject") }
            },
            dismissButton = {
                TextButton(onClick = onCancelReject, enabled = !busy) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EventReviewCard(
    event: Event,
    busy: Boolean,
    anyBusy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    fun fmt(ms: Long) = DateFormat.format("EEE d MMM yyyy, HH:mm", Date(ms)).toString()

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(event.title, style = MaterialTheme.typography.titleMedium)
            Text("Club: ${event.clubId}")
            Text("Venue: ${event.venue}")
            Text("${fmt(event.startTime)}  to  ${fmt(event.endTime)}")
            Text("Capacity ${event.capacity}  |  Points requested ${event.pointsRequested}")
            if (event.description.isNotBlank()) Text(event.description)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onApprove, enabled = !anyBusy) { Text(if (busy) "Working..." else "Approve") }
                OutlinedButton(onClick = onReject, enabled = !anyBusy) { Text("Reject") }
            }
        }
    }
}
