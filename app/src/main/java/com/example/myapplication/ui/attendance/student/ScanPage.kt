/*
 * The Scan page, as in the Figma "Attendance Verification" screens: scan the event's QR or type its code,
 * confirm with a fingerprint, then see whether it was recorded. Used by mainApp. The screens are laid out in
 * columns and rows, one screen at a time. Only the camera has its controls on top of it.
 */
package com.example.myapplication.ui.attendance.student

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.myapplication.attendance.AttendanceApi
import com.example.myapplication.attendance.DeviceKey
import com.example.myapplication.attendance.ScanManager
import com.example.myapplication.attendance.ScanQueue
import com.example.myapplication.attendance.properties.CheckInRecord
import com.example.myapplication.attendance.properties.Nonce
import com.example.myapplication.attendance.properties.Purpose
import com.example.myapplication.attendance.properties.QrPayload
import com.example.myapplication.attendance.properties.SavedScan
import com.example.myapplication.login.authentication.AuthManager
import com.example.myapplication.ui.attendance.component.CodeEntry
import com.example.myapplication.ui.attendance.component.CornerFrame
import com.example.myapplication.ui.attendance.component.ModeSwitch
import com.example.myapplication.ui.attendance.component.PendingButton
import com.example.myapplication.ui.attendance.component.QrCamera
import com.example.myapplication.ui.attendance.component.ResultCard
import com.example.myapplication.ui.attendance.component.ScanStep
import com.example.myapplication.ui.attendance.component.SetUpFingerprintButton
import com.example.myapplication.ui.attendance.component.askFingerprint
import com.example.myapplication.ui.attendance.component.fingerprintProblem
import com.example.myapplication.ui.attendance.component.noFingerprintYet
import com.example.myapplication.ui.components.Header
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.ScanGrey
import com.example.myapplication.ui.theme.ScanGreyDark
import com.example.myapplication.ui.theme.ScanGreyLight
import com.example.myapplication.ui.theme.White
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The student's Scan page. Scanning an event's check in QR signs the student up if needed and records them.
 *
 * @param modifier Layout changes from the caller.
 */
@Composable
fun ScanPage(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()
    val uid = if (LocalInspectionMode.current) null else AuthManager.currentUserId()
    // Signed out, the scans wait under their own name until someone signs in
    val owner = uid ?: ScanQueue.SIGNED_OUT

    var allowed by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var step by remember { mutableStateOf<ScanStep>(ScanStep.Ready) }
    var typing by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }
    var setupProblem by remember { mutableStateOf("") }
    // Changed after the phone's fingerprint setup, to check again
    var setupChecks by remember { mutableStateOf(0) }
    var pending by remember { mutableStateOf(0) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
    }

    // Make the phone's key and register it as soon as the page is opened with signal
    LaunchedEffect(uid, setupChecks) {
        setupProblem = fingerprintProblem(context)
        if (uid == null || setupProblem.isNotEmpty()) {
            return@LaunchedEffect
        }
        try {
            DeviceKey.createIfMissing(uid)
            val publicKey = DeviceKey.publicKey(uid) ?: return@LaunchedEffect
            // TESTING ONLY: the 24 hour wait after registering is switched off here.
            // Put the check back before submitting:
            //   val usableFrom = AttendanceApi.registerDevice(...)
            //   if (usableFrom > System.currentTimeMillis()) { setupProblem = "...24 hours from now." }
            AttendanceApi.registerDevice(publicKey, DeviceKey.certificates(uid))
        } catch (e: Exception) {
            // Without signal an already registered phone still scans
            print("Error: $e")
        }
    }

    // The number on the Pending Attendance button goes down as waiting scans are sent
    LaunchedEffect(owner) {
        while (true) {
            pending = waitingEvents(owner)
            delay(3000)
        }
    }

    // Asks for the fingerprint, signs the scan and sends it. wall, elapsed and boot are when it was scanned or typed
    suspend fun confirm(record: CheckInRecord, title: String, wall: Long, elapsed: Long, boot: Int) {
        if (activity == null) {
            step = ScanStep.Failed("Could not open the fingerprint prompt")
            return
        }
        // No fingerprint is asked for something already done
        val already = ScanManager.alreadySigned(uid, record.eventId, record.purpose, ScanManager.hasSignal(context))
        if (already != null) {
            step = ScanStep.Already(already)
            return
        }
        val prompt = if (record.purpose == Purpose.IN) "Check in" else "Check out"
        val cancelled: (String) -> Unit = { error -> step = ScanStep.Failed(error) }
        step = ScanStep.Confirm(title)

        // Signed out there is no account to sign with yet, the scan is kept and signed after logging in
        if (uid == null) {
            askFingerprint(activity, prompt, null, onError = cancelled) {
                ScanQueue.keepSignedOut(SavedScan(record, wall, elapsed, boot, signature = "", offline = true))
                pending = waitingEvents(owner)
                step = ScanStep.Passed("Saved on this phone. Log in to add it to your profile")
            }
            return
        }

        val signature = DeviceKey.signature(uid)
        if (signature == null) {
            step = ScanStep.Failed("Connect once so this phone can be registered")
            return
        }
        askFingerprint(activity, prompt, signature, onError = cancelled) { unlocked ->
            val signed = try {
                ScanManager.sign(unlocked!!, record, wall, elapsed, boot)
            } catch (e: Exception) {
                step = ScanStep.Failed("Could not sign the scan: " + e.message)
                return@askFingerprint
            }
            step = ScanStep.Busy
            scope.launch {
                val sent = ScanManager.send(context, SavedScan(record, wall, elapsed, boot, signed))
                pending = waitingEvents(owner)
                step = when {
                    sent.duplicate -> ScanStep.Already(sent.message)
                    sent.ok -> ScanStep.Passed(sent.message)
                    else -> ScanStep.Failed(sent.message)
                }
            }
        }
    }

    fun scanned(text: String) {
        val wall = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        val boot = AttendanceApi.bootCount(context)
        val payload = QrPayload.parse(text)
        if (payload == null) {
            step = ScanStep.Failed("This is not an s-CPD attendance code")
            return
        }
        val record = CheckInRecord(
            uid ?: "", payload.eventId, payload.purpose, payload.slot, payload.code, Nonce.generate()
        )
        step = ScanStep.Busy
        scope.launch {
            confirm(record, ScanManager.eventTitle(uid, payload.eventId, ScanManager.hasSignal(context)), wall, elapsed, boot)
        }
    }

    // A typed code names no event, so the server is asked which one it is
    fun typed() {
        val wall = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        val boot = AttendanceApi.bootCount(context)
        val entered = code
        if (uid == null) {
            step = ScanStep.Failed("Log in to type a code, or scan the QR instead")
            return
        }
        if (!ScanManager.hasSignal(context)) {
            step = ScanStep.Failed("Typing a code needs signal. Scan the QR instead")
            return
        }
        step = ScanStep.Busy
        scope.launch {
            try {
                val match = AttendanceApi.findByCode(entered)
                val record = CheckInRecord(uid, match.eventId, match.purpose, match.slot, entered, Nonce.generate())
                confirm(record, match.title, wall, elapsed, boot)
            } catch (e: Exception) {
                step = ScanStep.Failed(
                    if (AttendanceApi.canTryAgain(e)) "Typing a code needs signal. Scan the QR instead"
                    else e.message ?: "That code is wrong or has expired"
                )
            }
        }
    }

    val again: () -> Unit = {
        code = ""
        step = ScanStep.Ready
    }

    if (showHistory) {
        AttendanceHistoryPage(onBack = { showHistory = false }, modifier = modifier)
        return
    }

    // Grey behind the camera and the cards, white behind the code boxes
    val background = if (typing && step == ScanStep.Ready) {
        SolidColor(White)
    } else {
        Brush.linearGradient(listOf(ScanGrey, ScanGreyLight, ScanGreyDark))
    }

    Column(modifier = modifier.fillMaxSize()) {
        Header()
        val current = step
        if (current == ScanStep.Ready) {
            val camera = !typing && allowed && setupProblem.isEmpty()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(background)
            ) {
                // The camera fills the page, the controls are on top of it
                if (camera) {
                    QrCamera(onText = { text -> scanned(text) })
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        PendingButton(count = pending, onClick = { showHistory = true })
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (setupProblem.isNotEmpty()) {
                            Text(setupProblem, style = ErrorStyle, textAlign = TextAlign.Center)
                            if (noFingerprintYet(context)) {
                                Spacer(Modifier.height(12.dp))
                                SetUpFingerprintButton(onBack = { setupChecks++ })
                            }
                        } else if (typing) {
                            CodeEntry(code = code, onCodeChange = { code = it }, onContinue = { typed() })
                        } else if (!allowed) {
                            Text(
                                "The camera is needed to scan the QR code.",
                                style = BodyStyle,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
                        } else {
                            CornerFrame()
                        }
                    }
                    ModeSwitch(typing = typing, onChange = { typing = it })
                }
            }
        } else {
            val done = current is ScanStep.Passed || current is ScanStep.Failed || current is ScanStep.Already
            if (done) {
                BackHandler { again() }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(background),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ResultCard(step = current, onClick = { if (done) again() })
            }
        }
    }
}

// The number of events with a scan still to be sent, one event counts once
private fun waitingEvents(owner: String): Int {
    return ScanQueue.load(owner).filter { it.problem == null }.map { it.record.eventId }.distinct().size
}