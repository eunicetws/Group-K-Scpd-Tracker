package com.example.myapplication.ui.attendance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.attendance.ProjectorDisplay
import com.example.myapplication.attendance.ProjectorLogic
import com.example.myapplication.attendance.Purpose
import com.example.myapplication.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay

// Stateful: keeps the clock ticking and recomputes the code. Everything it shows
// comes from ProjectorLogic, which is unit tested.
@Composable
fun ProjectorScreen(
    eventId: String,
    eventTitle: String,
    secret: String,
    modifier: Modifier = Modifier
) {
    var purpose by remember { mutableStateOf(Purpose.IN) }
    var backupVisible by remember { mutableStateOf(false) }   // hidden unless the committee reveals it
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(250)
        }
    }

    // Keep the screen awake while it is being projected.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    ProjectorPage(
        display = ProjectorLogic.at(secret, eventId, purpose, now),
        purpose = purpose,
        eventTitle = eventTitle,
        onPurposeChange = {
            purpose = it
            backupVisible = false   // always hide the code again when switching IN/OUT
        },
        backupVisible = backupVisible,
        onToggleBackup = { backupVisible = !backupVisible },
        modifier = modifier
    )
}

// Stateless: just draws what it is given, so previews can use fixed values.
@Composable
fun ProjectorPage(
    display: ProjectorDisplay,
    purpose: Purpose,
    eventTitle: String,
    onPurposeChange: (Purpose) -> Unit,
    modifier: Modifier = Modifier,
    backupVisible: Boolean = false,
    onToggleBackup: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(eventTitle, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            if (purpose == Purpose.IN) "Scan to CHECK IN" else "Scan to CHECK OUT",
            style = MaterialTheme.typography.titleMedium
        )

        // White card with padding
        Box(
            Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(20.dp)
        ) {
            QrCodeImage(display.qrText, Modifier.fillMaxWidth())
        }

        // The backup code is hidden by default so it is not visible to the whole room.
        // The committee reveals it only for a student whose camera is not working.
        if (backupVisible) {
            Text("Backup code (for students whose camera fails)", style = MaterialTheme.typography.bodyMedium)
            Text(
                display.backupCode,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
        OutlinedButton(onClick = onToggleBackup) {
            Text(if (backupVisible) "Hide backup code" else "Show backup code")
        }
        Text("Changes in ${display.secondsLeft}s", style = MaterialTheme.typography.bodyMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PurposeButton("Check-in", purpose == Purpose.IN) { onPurposeChange(Purpose.IN) }
            PurposeButton("Check-out", purpose == Purpose.OUT) { onPurposeChange(Purpose.OUT) }
        }
    }
}

@Composable
private fun PurposeButton(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick) { Text(label) }
    }
}

private val previewDisplay = ProjectorLogic.at("preview-secret", "event1", Purpose.IN, 1_700_000_000_000L)

@Preview(showSystemUi = true)
@Composable
fun ProjectorPageCheckInPreview() {
    MyApplicationTheme { ProjectorPage(previewDisplay, Purpose.IN, "Chess Night", {}) }
}

@Preview(showSystemUi = true)
@Composable
fun ProjectorPageBackupVisiblePreview() {
    MyApplicationTheme {
        ProjectorPage(previewDisplay, Purpose.IN, "Chess Night", {}, backupVisible = true)
    }
}

@Preview(showSystemUi = true)
@Composable
fun ProjectorPageCheckOutPreview() {
    MyApplicationTheme {
        ProjectorPage(
            ProjectorLogic.at("preview-secret", "event1", Purpose.OUT, 1_700_000_000_000L),
            Purpose.OUT, "Chess Night", {}
        )
    }
}

