/*
 * The committee's QR screen. Used by AttendanceTab.
 */
package com.example.myapplication.ui.attendance.club

import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.BodyStyle
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.attendance.properties.ProjectorDisplay
import com.example.myapplication.attendance.properties.ProjectorLogic
import com.example.myapplication.attendance.properties.Purpose
import com.example.myapplication.ui.attendance.component.QrCodeImage
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.PageTitleStyle
import kotlinx.coroutines.delay

/**
 * The demo QR screen: it keeps the clock and makes the codes itself.
 *
 * @param eventId Id of the event.
 * @param eventTitle The event's title.
 * @param secret The secret the codes are made from.
 * @param modifier Layout changes from the caller.
 */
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

/**
 * The QR screen as it looks. It only draws what it is given.
 *
 * @param display The QR, code and seconds left.
 * @param purpose Sign in or out.
 * @param eventTitle The event's title.
 * @param onPurposeChange Called when the other button is tapped.
 * @param modifier Layout changes from the caller.
 * @param backupVisible True while the typed code is shown under the QR.
 * @param onToggleBackup Called to show or hide that code.
 * @param showBackup False hides the button for the typed code.
 * @param showQr False without signal: only the code and the buttons are shown.
 */
@Composable
fun ProjectorPage(
    display: ProjectorDisplay,
    purpose: Purpose,
    eventTitle: String,
    onPurposeChange: (Purpose) -> Unit,
    modifier: Modifier = Modifier,
    backupVisible: Boolean = false,
    onToggleBackup: () -> Unit = {},
    // False hides the button for the typed backup code
    showBackup: Boolean = true,
    // False without signal: only the code and the check-in and check-out buttons are shown
    showQr: Boolean = true
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        // The code alone sits in the middle of the page
        verticalArrangement = Arrangement.spacedBy(12.dp, if (showQr) Alignment.Top else Alignment.CenterVertically)
    ) {
        if (showQr) {
            Text(eventTitle, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(
                if (purpose == Purpose.IN) "Scan to CHECK IN" else "Scan to CHECK OUT",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (showQr) {
            // White card with padding
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(20.dp)
            ) {
                QrCodeImage(display.qrText, Modifier.fillMaxWidth())
            }
        }

        // The backup code is hidden by default so it is not visible to the whole room.
        // The committee reveals it only for a student whose camera is not working.
        if (backupVisible || !showQr) {
            if (showQr) {
                Text("Backup code (for students whose camera fails)", style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                display.backupCode,
                style = if (showQr) PageTitleStyle else MaterialTheme.typography.displaySmall
            )
        }
        if (showBackup && showQr) {
            OutlinedButton(onClick = onToggleBackup) {
                Text(if (backupVisible) "Hide backup code" else "Show backup code")
            }
        }
        if (showQr) {
            Text("Changes in ${display.secondsLeft}s", style = MaterialTheme.typography.bodyMedium)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PurposeButton("Check-in", purpose == Purpose.IN) { onPurposeChange(Purpose.IN) }
            PurposeButton("Check-out", purpose == Purpose.OUT) { onPurposeChange(Purpose.OUT) }
        }

        // Without signal the screen is only the code and the buttons
        if (showQr) {
            ShareSteps()
        }
    }
}

/**
 * How to mirror the phone to a laptop, under a divider. A picture of the QR would not do, it keeps changing.
 */
@Composable
private fun ShareSteps() {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), thickness = 2.dp, color = LightBlue)
        Text("How to share this QR to your laptop", style = SectionTitleStyle)
        Text(
            "Your laptop shows what is on your phone, so the QR keeps changing there too. You need a Windows " +
                "laptop. Turn Wi-Fi on for both. They connect to each other directly, so it does not matter which " +
                "network they are on, and eduroam is fine.",
            style = BodyStyle
        )

        Text("First, on your laptop", style = SmallTitleStyle)
        Text("1. Press the Windows key, type Projecting to this PC and open it.", style = BodyStyle)
        Text(
            "2. If it asks you to add Wireless Display, select Optional features, add it, then come back.",
            style = BodyStyle
        )
        Text("3. Set the first box to Available everywhere on secure networks.", style = BodyStyle)
        Text(
            "4. Press the Windows key, type Wireless Display (or Connect), open it and leave it open.",
            style = BodyStyle
        )

        Text("Then, on this phone", style = SmallTitleStyle)
        Text("5. Swipe down twice from the top of the screen.", style = BodyStyle)
        Text("6. Tap Smart View. On some phones it is called Cast or Screen cast.", style = BodyStyle)
        Text("7. Tap your laptop's name, then Start now. Accept on the laptop if it asks.", style = BodyStyle)
        Text("8. Come back to this screen. On the laptop, make the window full screen.", style = BodyStyle)

        Text("Good to know", style = SmallTitleStyle)
        Text(
            "If your laptop does not appear, connect the phone with a USB cable and use a screen mirroring " +
                "program such as scrcpy.",
            style = BodyStyle
        )
        Text(
            "Everything on your phone is shown, so turn on Do Not Disturb to hide your messages.",
            style = BodyStyle
        )
        Text("To stop, swipe down, tap Smart View, then Disconnect.", style = BodyStyle)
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

