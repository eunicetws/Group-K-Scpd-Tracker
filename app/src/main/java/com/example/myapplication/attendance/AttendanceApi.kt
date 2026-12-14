/*
 * Calls the attendance cloud functions in functions/attendance.js.
 */
package com.example.myapplication.attendance

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.example.myapplication.attendance.properties.CodeBatch
import com.example.myapplication.attendance.properties.Purpose
import com.example.myapplication.attendance.properties.SavedScan
import com.example.myapplication.attendance.properties.ScanResult
import com.example.myapplication.attendance.properties.TypedMatch
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.tasks.await

/**
 * The attendance calls. Each one throws with a message to show when the server refuses.
 */
object AttendanceApi {

    private val functions: FirebaseFunctions
        get() = FirebaseFunctions.getInstance("us-central1")

    private suspend fun call(name: String, data: Map<String, Any?>): Map<*, *> {
        val reply = functions.getHttpsCallable(name).withTimeout(15, TimeUnit.SECONDS).call(data).await()
        return reply.getData() as? Map<*, *> ?: throw Exception("The server gave no answer")
    }

    /**
     * Checks whether a failed call could work later, for example with no signal. Then the scan is saved.
     *
     * @param error The error of the call.
     * @return False if the server looked at the request and refused it.
     */
    fun canTryAgain(error: Exception): Boolean {
        val code = (error as? FirebaseFunctionsException)?.code ?: return true
        return code != FirebaseFunctionsException.Code.FAILED_PRECONDITION &&
                code != FirebaseFunctionsException.Code.INVALID_ARGUMENT &&
                code != FirebaseFunctionsException.Code.PERMISSION_DENIED
    }

    /**
     * Gets the codes the QR shows. The secret they are made from stays on the server.
     *
     * @param eventId Id of the event.
     * @return The codes for the whole event, up to 24 hours at a time.
     * @throws Exception If the user is not committee of the club, the event is not open or there is no signal.
     */
    suspend fun getQrCodes(eventId: String): CodeBatch {
        val reply = call("getQrCodes", mapOf("eventId" to eventId))
        val codes = reply["codes"] as Map<*, *>
        val serverTime = (reply["serverTime"] as Number).toLong()
        return CodeBatch(
            startSlot = (reply["startSlot"] as Number).toLong(),
            checkIn = codes["IN"] as String,
            checkOut = codes["OUT"] as String,
            clockOffset = serverTime - System.currentTimeMillis()
        )
    }

    /**
     * Finds the event a typed code belongs to. The record is then signed and sent like a scanned one.
     *
     * @param code The 6 characters that were typed.
     * @return The event it belongs to.
     * @throws Exception If the code is wrong or has expired, the user is logged out or there is no signal.
     */
    suspend fun findByCode(code: String): TypedMatch {
        val reply = call("findByCode", mapOf("code" to code))
        return TypedMatch(
            eventId = reply["eventId"] as String,
            title = reply["title"] as String,
            purpose = Purpose.valueOf(reply["purpose"] as String),
            slot = (reply["slot"] as Number).toLong()
        )
    }

    /**
     * Makes a code that lets a laptop show the event's QR on the web page, without logging in there.
     *
     * @param eventId Id of the event.
     * @return The code to type into the page.
     * @throws Exception If the user is not committee of the club, the event has ended or there is no signal.
     */
    suspend fun createProjectorLink(eventId: String): String {
        return call("createProjectorLink", mapOf("eventId" to eventId))["code"] as String
    }

    /**
     * Saves the public key of this phone as the one the user records attendance with.
     *
     * @param publicKey The key.
     * @param chain The key's certificates.
     * @return When the phone may record attendance, in milliseconds.
     * @throws Exception If the save fails.
     */
    suspend fun registerDevice(publicKey: String, chain: List<String>): Long {
        val reply = call("registerDevice", mapOf("publicKey" to publicKey, "chain" to chain))
        return (reply["usableFrom"] as Number).toLong()
    }

    /**
     * Sends signed scans to be checked and recorded.
     *
     * @param context Used to read how often the phone was switched on.
     * @param scans The scans.
     * @return The server's answer for each.
     * @throws Exception If they could not be sent or were all refused.
     */
    suspend fun submit(context: Context, scans: List<SavedScan>): List<ScanResult> {
        val reply = call(
            "submitAttendance",
            mapOf(
                "records" to scans.map { it.toMap() },
                "elapsedNow" to SystemClock.elapsedRealtime(),
                "bootCountNow" to bootCount(context)
            )
        )
        return (reply["results"] as List<*>).map { item ->
            val result = item as Map<*, *>
            ScanResult(
                nonce = result["nonce"] as? String ?: "",
                accepted = result["status"] == "OK",
                message = result["message"] as? String ?: "",
                duplicate = result["status"] == "DUPLICATE"
            )
        }
    }

    /**
     * Gets how many times the phone has been switched on.
     *
     * @param context Used to read the setting.
     * @return The count, or 0 if it can not be read.
     */
    fun bootCount(context: Context): Int {
        return Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
    }
}
