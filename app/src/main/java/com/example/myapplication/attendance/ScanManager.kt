/*
 * Signs, checks and sends scans. Used by the Scan page and by the scans claimed after
 * logging in.
 */
package com.example.myapplication.attendance

import com.example.myapplication.events.properties.Participants
import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.attendance.properties.AttendanceRules
import android.content.Context
import android.net.ConnectivityManager
import android.util.Base64
import com.example.myapplication.attendance.properties.CheckInRecord
import com.example.myapplication.attendance.properties.Purpose
import com.example.myapplication.attendance.properties.SavedScan
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.ParticipantsManager
import com.example.myapplication.login.isOnline
import com.example.myapplication.offline.OfflineCache
import java.security.Signature
import kotlinx.coroutines.withTimeoutOrNull

/** What happened to a signed scan: whether it counts, and what to show. */
data class Sent(val ok: Boolean, val message: String, val duplicate: Boolean = false)

/**
 * Signs, checks and sends the scans of the Scan page.
 */
object ScanManager {

    /**
     * Signs a scan with the unlocked key, over the same text the server checks.
     *
     * @param unlocked The signature the fingerprint unlocked.
     * @param record What was scanned.
     * @param wall The phone's clock at the scan.
     * @param elapsed Time since the phone was switched on at the scan.
     * @param boot How many times the phone had been switched on.
     * @return The signature as Base64 text.
     * @throws java.security.SignatureException If the key can not sign.
     */
    fun sign(unlocked: Signature, record: CheckInRecord, wall: Long, elapsed: Long, boot: Int): String {
        unlocked.update(record.signedMessage(wall, elapsed, boot).toByteArray())
        return Base64.encodeToString(unlocked.sign(), Base64.NO_WRAP)
    }

    /**
     * Checks for signal. Without it the server is not waited for, so the page answers at once.
     *
     * @param context Any context.
     * @return True if the phone is online.
     */
    fun hasSignal(context: Context): Boolean {
        return isOnline(context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager)
    }

    /**
     * Sends a signed scan, or keeps it for later without signal. A refused one is kept for the history. Before a
     * check out, waiting scans are sent first, so its check in is not overtaken and refused.
     *
     * @param context Used to check for signal and to schedule the upload.
     * @param scan The signed scan.
     * @return What happened to it.
     */
    suspend fun send(context: Context, scan: SavedScan): Sent {
        if (!hasSignal(context)) {
            ScanQueue.add(context, scan)
            return Sent(true, "No signal. Saved as Pending, it will be sent later")
        }
        if (scan.record.purpose == Purpose.OUT && !ScanQueue.send(context, scan.record.studentId)) {
            // The check in could not be sent yet, this one waits behind it
            ScanQueue.add(context, scan)
            return Sent(true, "No signal. Saved as Pending, it will be sent later")
        }
        return try {
            val answer = AttendanceApi.submit(context, listOf(scan)).first()
            // A repeat is not a failure, so it stays out of the history
            if (!answer.accepted && !answer.duplicate) {
                ScanQueue.keepRefused(scan, answer.message)
            }
            Sent(answer.accepted, answer.message, answer.duplicate)
        } catch (e: Exception) {
            if (AttendanceApi.canTryAgain(e)) {
                ScanQueue.add(context, scan)
                Sent(true, "No signal. Saved as Pending, it will be sent later")
            } else {
                val reason = e.message ?: "Refused"
                ScanQueue.keepRefused(scan, reason)
                Sent(false, reason)
            }
        }
    }

    /**
     * Checks whether this event was already signed in or out, by a scan waiting on the phone or on the server.
     *
     * @param uid Id of the user, or null while logged out.
     * @param eventId Id of the event.
     * @param purpose Whether this scan signs in or out.
     * @param online False to look only at the phone.
     * @return What to tell the user, or null if it has not been done.
     */
    suspend fun alreadySigned(uid: String?, eventId: String, purpose: Purpose, online: Boolean): String? {
        val message = "You have already signed " + (if (purpose == Purpose.IN) "in" else "out") + " for this event"
        val waiting = ScanQueue.load(uid ?: ScanQueue.SIGNED_OUT)
            .filter { it.problem == null && it.record.eventId == eventId }
        var participation: Participants? = null
        var minimum: Int? = null
        if (uid != null && online) {
            try {
                participation = withTimeoutOrNull(3000) {
                    ParticipantsManager.getSignUps(uid).firstOrNull { it.eventId == eventId }
                }
                minimum = withTimeoutOrNull(3000) {
                    EventManager.getEventsByIds(listOf(eventId)).firstOrNull()?.minimumMinutes
                }
            } catch (e: Exception) {
                // The server checks again when the scan is sent
                print("Error: $e")
            }
        }
        if (minimum == null && uid != null) {
            minimum = OfflineCache.load(uid, null)?.events?.firstOrNull { it.id == eventId }?.minimumMinutes
        }
        val checkIns = waiting.filter { it.record.purpose == Purpose.IN }.map { it.scanWall } +
            listOfNotNull(participation?.checkIn?.time)
        val checkOuts = waiting.filter { it.record.purpose == Purpose.OUT }.map { it.scanWall } +
            listOfNotNull(participation?.checkOut?.time)
        val done = AttendanceRules.alreadyScanned(
            purpose, checkIns, checkOuts, minimum ?: EventRules.DEFAULT_MINIMUM_MINUTES
        )
        return if (done) message else null
    }

    /**
     * Finds the event's title for the fingerprint card. Without signal the saved events are used.
     *
     * @param uid Id of the user, or null while logged out.
     * @param eventId Id of the event.
     * @param online False to look only at the phone.
     * @return The title, or "This event" if it is not known.
     */
    suspend fun eventTitle(uid: String?, eventId: String, online: Boolean): String {
        val loaded = try {
            if (!online) null else {
                withTimeoutOrNull(3000) { EventManager.getEventsByIds(listOf(eventId)).firstOrNull()?.title }
            }
        } catch (e: Exception) {
            print("Error: $e")
            null
        }
        val saved = if (uid == null) null else OfflineCache.load(uid, null)?.events?.firstOrNull { it.id == eventId }?.title
        return loaded ?: saved ?: "This event"
    }
}
