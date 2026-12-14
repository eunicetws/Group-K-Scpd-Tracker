/*
 * Admin: everyone who attended one event, the points they were given, and invalidating a record. Opened from an
 * approved event on the Event approval tab.
 */
package com.example.myapplication.ui.attendance.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.Format
import com.example.myapplication.attendance.AdminAttendanceApi
import com.example.myapplication.attendance.properties.AdminAttendanceRules
import com.example.myapplication.attendance.properties.AttendanceRecord
import com.example.myapplication.ui.components.HeaderBack
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.White
import com.example.myapplication.ui.theme.boxColors
import kotlinx.coroutines.launch

/**
 * The attendance of one event, loaded from the server. It loads again after a record is invalidated.
 *
 * @param eventId Id of the event.
 * @param title The event's title.
 * @param onBack Called when the back arrow is tapped.
 */
@Composable
fun AdminAttendancePage(eventId: String, title: String, onBack: () -> Unit) {
    var records by remember(eventId) { mutableStateOf<List<AttendanceRecord>?>(null) }
    var message by remember(eventId) { mutableStateOf<String?>(null) }
    var reload by remember(eventId) { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val inPreviewPane = LocalInspectionMode.current

    BackHandler { onBack() }

    LaunchedEffect(eventId, reload) {
        if (inPreviewPane) {
            return@LaunchedEffect
        }
        try {
            records = AdminAttendanceApi.getAttendance(eventId)
        } catch (e: Exception) {
            message = "Could not load attendance: " + e.message
        }
    }

    AdminAttendanceContent(
        title = title,
        records = records,
        message = message,
        onBack = onBack,
        onInvalidate = { record, reason ->
            message = "Invalidating..."
            scope.launch {
                try {
                    AdminAttendanceApi.invalidate(eventId, record.uid, reason)
                    message = record.name + "'s attendance was invalidated"
                    reload++
                } catch (e: Exception) {
                    message = "Could not invalidate: " + e.message
                }
            }
        }
    )
}

/**
 * The attendance list with no Firebase.
 *
 * @param title The event's title.
 * @param records The records, or null while they load.
 * @param message What happened last, or null.
 * @param onBack Called when the back arrow is tapped.
 * @param onInvalidate Called with the record and the reason once the admin confirms.
 */
@Composable
fun AdminAttendanceContent(
    title: String,
    records: List<AttendanceRecord>?,
    message: String?,
    onBack: () -> Unit,
    onInvalidate: (AttendanceRecord, String) -> Unit
) {
    var invalidating by remember { mutableStateOf<AttendanceRecord?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(White)
    ) {
        HeaderBack(onBackClick = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = SectionTitleStyle)
            if (message != null) {
                Text(message, style = BodyStyle)
            }
            if (records == null) {
                Text("Loading...", style = HintStyle)
            } else if (records.isEmpty()) {
                Text("Nobody has checked in", style = HintStyle)
            } else {
                for (record in records) {
                    RecordCard(record, onInvalidate = { invalidating = record })
                }
            }
        }
    }

    val record = invalidating
    if (record != null) {
        InvalidateDialog(
            name = record.name,
            onCancel = { invalidating = null },
            onConfirm = { reason ->
                invalidating = null
                onInvalidate(record, reason)
            }
        )
    }
}

/**
 * One student's attendance: their times, points and any warnings, with Invalidate.
 *
 * @param record The record.
 * @param onInvalidate Called when Invalidate is tapped.
 */
@Composable
private fun RecordCard(record: AttendanceRecord, onInvalidate: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(record.name, style = BodyStyle, color = Navy)
            Text("Student ID: " + record.studentId, style = HintStyle)
            Text("Check in: " + Format.formatTime(record.checkIn), style = BodyStyle)
            Text("Check out: " + Format.formatTime(record.checkOut), style = BodyStyle)
            Text("Points: " + record.points, style = BodyStyle)
            if (record.flags.isNotEmpty()) {
                Text("Warnings: " + record.flags.joinToString(), style = HintStyle)
            }
            if (record.invalidReason != null) {
                Text("Invalidated: " + record.invalidReason, style = ErrorStyle)
            } else {
                TextButton(onClick = onInvalidate) { Text("Invalidate") }
            }
        }
    }
}

/**
 * Asks for the reason before invalidating a record.
 *
 * @param name The student's name.
 * @param onCancel Called when Cancel is tapped.
 * @param onConfirm Called with the reason.
 */
@Composable
private fun InvalidateDialog(name: String, onCancel: () -> Unit, onConfirm: (String) -> Unit) {
    var reason by remember { mutableStateOf("") }
    val error = AdminAttendanceRules.reasonError(reason)

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Invalidate $name's attendance?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Their points for this event are taken back. This can not be undone here.", style = BodyStyle)
                OutlinedTextField(
                    value = reason,
                    onValueChange = { text -> reason = text },
                    label = { Text("Reason") },
                    colors = boxColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason) }, enabled = error == null) { Text("Invalidate") }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
    )
}

@Preview(showBackground = true, heightDp = 800)
@Composable
fun AdminAttendancePreview() {
    MyApplicationTheme {
        AdminAttendanceContent(
            title = "Hackathon",
            records = listOf(
                AttendanceRecord("1", "Jane Tan", "20512345", 0L, 3_600_000L, 5, listOf("SAVED_OFFLINE"), null),
                AttendanceRecord("2", "Ali Rahman", "20598765", 0L, null, 0, emptyList(), "Left early")
            ),
            message = null,
            onBack = {},
            onInvalidate = { _, _ -> }
        )
    }
}
