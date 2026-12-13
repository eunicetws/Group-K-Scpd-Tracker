/*
 * Committee: the Attendance tab of an approved event.
 * Used by ApprovedEventFooter, and by the offline page of the committee app.
 */
package com.example.myapplication.ui.attendance.club

import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.attendance.AttendanceApi
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Button
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.attendance.CodeStore
import com.example.myapplication.attendance.properties.AttendancePhase
import com.example.myapplication.attendance.properties.AttendanceRules
import com.example.myapplication.attendance.properties.AttendanceToken
import com.example.myapplication.attendance.properties.ProjectorDisplay
import com.example.myapplication.attendance.properties.Purpose
import com.example.myapplication.attendance.properties.QrPayload
import com.example.myapplication.events.properties.Event
import com.example.myapplication.login.rememberIsOnline
import com.example.myapplication.ui.components.HeaderBack
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.PageTitleStyle
import com.example.myapplication.ui.theme.White
import kotlinx.coroutines.delay

/**
 * Coming soon before attendance opens, the rotating QR while it is open, and a note after it has ended. The codes
 * come from the server, which keeps the secret. The whole event's codes are downloaded while online, so without
 * signal only the typed code is shown, and keeps changing.
 *
 * @param event The approved event.
 * @param modifier Layout changes from the caller.
 * @param onBack Called when Back is tapped.
 */
@Composable
fun AttendanceTab(event: Event, modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var purpose by remember { mutableStateOf(Purpose.IN) }
    var live by remember { mutableStateOf(CodeStore.load(event.id)) }
    var message by remember { mutableStateOf("") }
    // The typed code is hidden until asked for, so it is not on show to the whole room
    var codeVisible by remember { mutableStateOf(false) }
    // With signal the QR is shown, without it only the typed code
    val online = rememberIsOnline()

    // The QR follows the server's clock, in case this phone's is wrong
    val offset = live?.clockOffset ?: 0L
    val phase = AttendanceRules.phase(now + offset, event.startTime, event.endTime)
    val slot = AttendanceToken.slotAt(now + offset)
    val code = live?.codeFor(purpose, slot)

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(250)
        }
    }

    // Download the codes, and again before the saved ones run out
    LaunchedEffect(event.id, phase) {
        if (phase == AttendancePhase.ENDED) {
            CodeStore.delete(event.id)
        }
        while (phase != AttendancePhase.ENDED) {
            try {
                CodeStore.download(event, System.currentTimeMillis())
                live = CodeStore.load(event.id)
                message = ""
            } catch (e: Exception) {
                message = e.message ?: "Could not get the QR codes"
            }
            delay(10_000)
        }
    }

    // The screen stays on while the QR is shown
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(White),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HeaderBack(onBackClick = onBack)
        if (phase != AttendancePhase.OPEN) {
            ClosedNotice(AttendanceRules.caption(phase), modifier = Modifier.weight(1f))
            if (phase == AttendancePhase.ENDED) {
                Note("You can still add participants on the Sign-ups and participants tab.")
            }
        } else if (code == null) {
            Spacer(Modifier.weight(1f))
            Note(if (message.isEmpty()) "Getting the QR codes…" else if (online) "Connect to the internet to show the QR" else "No code saved for this event")
            Note(message)
            Spacer(Modifier.weight(1f))
        } else {
            ProjectorPage(
                display = ProjectorDisplay(
                    qrText = QrPayload(event.id, purpose, slot, code).encode(),
                    backupCode = code.take(AttendanceToken.TYPED_LENGTH),
                    secondsLeft = ((AttendanceToken.millisUntilNextSlot(now + offset) + 999) / 1000).toInt()
                ),
                purpose = purpose,
                eventTitle = event.title,
                onPurposeChange = { picked ->
                    purpose = picked
                    codeVisible = false
                },
                modifier = Modifier.weight(1f),
                backupVisible = codeVisible,
                onToggleBackup = { codeVisible = !codeVisible },
                showQr = online,
                below = { ShowOnLaptop(event.id) }
            )
        }
    }
}

/**
 * One button that gets a code for showing the QR on a laptop, then where to type it.
 *
 * @param eventId Id of the event.
 */
@Composable
private fun ShowOnLaptop(eventId: String) {
    val scope = rememberCoroutineScope()
    var linkCode by remember(eventId) { mutableStateOf("") }
    var problem by remember(eventId) { mutableStateOf("") }
    var asking by remember(eventId) { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), thickness = 2.dp, color = LightBlue)
        if (linkCode.isEmpty()) {
            Button(
                enabled = !asking,
                onClick = {
                    asking = true
                    problem = ""
                    scope.launch {
                        try {
                            linkCode = AttendanceApi.createProjectorLink(eventId)
                        } catch (e: Exception) {
                            problem = e.message ?: "Could not get a code"
                        }
                        asking = false
                    }
                }
            ) { Text(if (asking) "Getting a code…" else "Show on laptop") }
            Note(problem)
        } else {
            Text("On the laptop, open", style = BodyStyle)
            Text(FirebaseApp.getInstance().options.projectId + ".web.app", style = SmallTitleStyle)
            Spacer(Modifier.height(8.dp))
            Text("and type", style = BodyStyle)
            Text(linkCode, style = PageTitleStyle)
        }
    }
}

/**
 * What shows while attendance is not open: the goose and why.
 *
 * @param caption "Event has not started" or "Event has ended".
 * @param modifier Layout changes from the caller.
 */
@Composable
private fun ClosedNotice(caption: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.icon_goose),
            contentDescription = null,
            modifier = Modifier.size(130.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(caption, style = PageTitleStyle, textAlign = TextAlign.Center)
    }
}

/**
 * A centred line of grey text, nothing if it is empty.
 *
 * @param text The line.
 */
@Composable
private fun Note(text: String) {
    if (text.isNotEmpty()) {
        Text(
            text,
            style = HintStyle,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 6.dp)
        )
    }
}
