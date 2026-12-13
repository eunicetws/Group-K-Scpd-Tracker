/*
 * Adds the scans made while signed out, after logging in. Used by
 * mainApp.
 */
package com.example.myapplication.ui.attendance.student

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.fragment.app.FragmentActivity
import com.example.myapplication.Format
import com.example.myapplication.attendance.AttendanceApi
import com.example.myapplication.attendance.DeviceKey
import com.example.myapplication.attendance.ScanManager
import com.example.myapplication.attendance.ScanQueue
import com.example.myapplication.attendance.properties.Purpose
import com.example.myapplication.login.authentication.AuthManager
import com.example.myapplication.ui.attendance.component.fingerprintProblem
import com.example.myapplication.ui.attendance.component.waitForFingerprint
import com.example.myapplication.ui.components.MessagePopup
import java.security.Signature

/**
 * Adds the scans made while signed out to the account now logged in, without asking. The phone's key only signs after
 * a fingerprint, so the prompt comes up once for each scan, then what happened is shown. A cancelled scan stays on the
 * phone and is tried again the next time the app opens.
 */
@Composable
fun SignedOutScans() {
    if (LocalInspectionMode.current) {
        return
    }
    val context = LocalContext.current
    val activity = context as? FragmentActivity ?: return
    val uid = AuthManager.currentUserId() ?: return
    var message by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(uid) {
        for (saved in ScanQueue.load(ScanQueue.SIGNED_OUT)) {
            val nonce = saved.record.nonce
            val already = ScanManager.alreadySigned(uid, saved.record.eventId, saved.record.purpose, ScanManager.hasSignal(context))
            if (already != null) {
                ScanQueue.remove(ScanQueue.SIGNED_OUT, nonce)
                message = already
                failed = false
                continue
            }
            var problem = fingerprintProblem(context)
            var signature: Signature? = null
            if (problem.isEmpty()) {
                // Registers this phone for the user if it was not yet
                try {
                    DeviceKey.createIfMissing(uid)
                    val publicKey = DeviceKey.publicKey(uid)
                    if (publicKey != null) {
                        AttendanceApi.registerDevice(publicKey, DeviceKey.certificates(uid))
                    }
                } catch (e: Exception) {
                    // Without signal an already registered phone can still sign, the scan is then sent later
                    print("Error: $e")
                }
                signature = DeviceKey.signature(uid)
                if (signature == null) {
                    problem = "Connect once so this phone can be registered"
                }
            }
            if (signature == null) {
                message = problem
                failed = true
                break
            }
            val what = if (saved.record.purpose == Purpose.IN) "Check in" else "Check out"
            val unlocked = waitForFingerprint(activity, what + " at " + Format.formatTime(saved.scanWall), signature)
                ?: break
            val record = saved.record.copy(studentId = uid)
            try {
                val signed = ScanManager.sign(unlocked, record, saved.scanWall, saved.scanElapsed, saved.bootCount)
                ScanQueue.remove(ScanQueue.SIGNED_OUT, nonce)
                val sent = ScanManager.send(context, saved.copy(record = record, signature = signed))
                message = sent.message
                failed = !sent.ok && !sent.duplicate
            } catch (e: Exception) {
                message = "Could not sign the scan: " + e.message
                failed = true
            }
        }
    }

    if (message.isNotEmpty()) {
        MessagePopup(message = message, isError = failed, onClose = { message = "" })
    }
}
