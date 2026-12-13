/*
 * Scans that could not be sent: saved on the phone only until the server has them.
 */
package com.example.myapplication.attendance

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.myapplication.attendance.properties.AttendanceRules
import com.example.myapplication.attendance.properties.SavedScan
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONArray
import org.json.JSONObject

/**
 * The waiting and refused scans of each user.
 */
object ScanQueue {

    private const val WORK = "upload_scans"

    /**
     * Where scans made while signed out wait, with no user and no signature, until someone signs in and confirms
     * they are theirs. It can be used as the uid of load and remove.
     */
    const val SIGNED_OUT = "signed_out"

    /**
     * Keeps a scan made while signed out on the phone. It is not sent until claimed.
     *
     * @param scan The scan, with no user and no signature.
     */
    fun keepSignedOut(scan: SavedScan) {
        save(SIGNED_OUT, load(SIGNED_OUT) + scan)
    }

    /**
     * Reads a user's scans that are still on the phone.
     *
     * @param uid Id of the user.
     * @return The waiting and refused scans, oldest first.
     */
    fun load(uid: String): List<SavedScan> {
        val text = LocalStore.load(LocalStore.PENDING + uid) ?: return emptyList()
        return try {
            val array = JSONArray(text)
            List(array.length()) { SavedScan.fromJson(array.getJSONObject(it)) }
        } catch (e: Exception) {
            print("Error: $e")
            emptyList()
        }
    }

    private fun save(uid: String, scans: List<SavedScan>) {
        if (scans.isEmpty()) {
            LocalStore.remove(LocalStore.PENDING + uid)
        } else {
            LocalStore.save(LocalStore.PENDING + uid, JSONArray(scans.map { it.toJson() }).toString())
        }
    }

    /**
     * Saves a scan that could not be sent and sends it when there is signal.
     *
     * @param context Used to schedule the upload.
     * @param scan The signed scan.
     */
    fun add(context: Context, scan: SavedScan) {
        val uid = scan.record.studentId
        save(uid, load(uid) + scan.copy(offline = true))
        upload(context)
    }

    /**
     * Keeps a scan the server refused straight away, so the history can show why. It is not sent again.
     *
     * @param scan The signed scan.
     * @param reason Why it was refused.
     */
    fun keepRefused(scan: SavedScan, reason: String) {
        val uid = scan.record.studentId
        save(uid, load(uid).filter { it.record.nonce != scan.record.nonce } + scan.copy(problem = reason))
    }

    /**
     * Removes a scan, for example a refused one the user has read.
     *
     * @param uid Id of the user.
     * @param nonce The scan's number.
     */
    fun remove(uid: String, nonce: String) {
        save(uid, load(uid).filter { it.record.nonce != nonce })
    }

    /**
     * Schedules sending the waiting scans once the phone has signal. It replaces an earlier attempt that is waiting
     * to retry, so opening the app sends at once. Sending a scan twice is harmless, the server counts it once.
     *
     * @param context Any context of the app.
     */
    fun upload(context: Context) {
        val request = OneTimeWorkRequestBuilder<ScanUploadWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, request)
    }

    /**
     * Sends the waiting scans now. Accepted ones are deleted from the phone, refused ones keep the reason.
     *
     * @param context Any context of the app.
     * @param uid Id of the user.
     * @return False if they could not be sent and should be tried again.
     */
    suspend fun send(context: Context, uid: String): Boolean {
        val now = System.currentTimeMillis()
        val waiting = load(uid).filter { it.problem == null }.take(50)
        if (waiting.isEmpty()) {
            return true
        }
        val (old, recent) = waiting.partition { now - it.scanWall > AttendanceRules.KEEP_PENDING_MILLIS }
        val problems = old.associate { it.record.nonce to "Not sent within 3 months" }.toMutableMap()
        val accepted = mutableSetOf<String>()
        if (recent.isNotEmpty()) {
            try {
                for (result in AttendanceApi.submit(context, recent)) {
                    // A repeat needs nothing more, so it leaves the phone like an accepted one
                    if (result.accepted || result.duplicate) {
                        accepted.add(result.nonce)
                    } else {
                        problems[result.nonce] = result.message
                    }
                }
            } catch (e: Exception) {
                print("Error: $e")
                if (AttendanceApi.canTryAgain(e)) {
                    return false
                }
                for (scan in recent) {
                    problems[scan.record.nonce] = e.message ?: "Refused"
                }
            }
        }
        // Read again, a scan may have been added while sending
        save(uid, load(uid).filter { it.record.nonce !in accepted }.map { scan ->
            scan.copy(problem = problems[scan.record.nonce] ?: scan.problem)
        })
        return true
    }
}

/**
 * The job that sends waiting scans when the signal returns, even if the app was closed.
 */
class ScanUploadWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        LocalStore.init(applicationContext)
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        return if (ScanQueue.send(applicationContext, uid)) Result.success() else Result.retry()
    }
}
