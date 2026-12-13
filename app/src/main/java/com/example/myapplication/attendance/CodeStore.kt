/*
 * The QR codes of an event saved on the committee phone, encrypted, so the QR and typed code work without signal.
 * They are downloaded by themselves while online.
 */
package com.example.myapplication.attendance

import com.example.myapplication.attendance.properties.AttendancePhase
import com.example.myapplication.attendance.properties.AttendanceRules
import com.example.myapplication.attendance.properties.AttendanceToken
import com.example.myapplication.attendance.properties.CodeBatch
import com.example.myapplication.events.properties.Event
import org.json.JSONObject

/**
 * Saved QR codes by event.
 */
object CodeStore {

    private fun name(eventId: String) = LocalStore.CODES + "now_" + eventId

    /**
     * Downloads an event's codes, unless enough are saved already. Events that have ended, or that open more than 48
     * hours from now, are left.
     *
     * @param event An approved event of the committee's club.
     * @param now The current time, in milliseconds.
     * @throws Exception If they can not be downloaded.
     */
    suspend fun download(event: Event, now: Long) {
        val phase = AttendanceRules.phase(now, event.startTime, event.endTime)
        val opensAt = event.startTime - AttendanceRules.OPEN_BEFORE_MILLIS
        if (phase == AttendancePhase.ENDED || opensAt - now > 48 * 60 * 60 * 1000L) {
            return
        }
        val saved = load(event.id)
        // Fewer than a few minutes left
        if (saved == null || saved.endSlot - AttendanceToken.slotAt(now + saved.clockOffset) < 20) {
            save(event.id, AttendanceApi.getQrCodes(event.id))
        }
    }

    /**
     * Saves the codes the server sent.
     *
     * @param eventId Id of the event.
     * @param batch The codes.
     */
    fun save(eventId: String, batch: CodeBatch) {
        val json = JSONObject()
            .put("startSlot", batch.startSlot)
            .put("checkIn", batch.checkIn)
            .put("checkOut", batch.checkOut)
            .put("clockOffset", batch.clockOffset)
        LocalStore.save(name(eventId), json.toString())
    }

    /**
     * Reads saved codes.
     *
     * @param eventId Id of the event.
     * @return The codes, or null if none are saved.
     */
    fun load(eventId: String): CodeBatch? {
        val text = LocalStore.load(name(eventId)) ?: return null
        return try {
            val json = JSONObject(text)
            CodeBatch(
                json.getLong("startSlot"),
                json.getString("checkIn"),
                json.getString("checkOut"),
                json.getLong("clockOffset")
            )
        } catch (e: Exception) {
            print("Error: $e")
            null
        }
    }

    /**
     * Removes an event's codes, when its attendance has ended.
     *
     * @param eventId Id of the event.
     */
    fun delete(eventId: String) {
        LocalStore.remove(name(eventId))
    }
}
