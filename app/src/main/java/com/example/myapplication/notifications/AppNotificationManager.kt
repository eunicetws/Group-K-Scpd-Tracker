package com.example.myapplication.notifications

import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.Date

data class AppNotification(
    val id: String,
    val notification: String,
    val time: Date?
)

object AppNotificationManager {

    private const val NOTIFICATIONS = "notifications"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    /**
     * Params: uid, notification
     *
     * Saves one notification for the user, for the Notification page. Each one is its own row.
     */
    fun add(uid: String, notification: String) {
        val data = hashMapOf<String, Any>(
            "uid" to uid,
            "notification" to notification,
            "time" to FieldValue.serverTimestamp()
        )
        db.collection(NOTIFICATIONS).add(data)
            .addOnFailureListener { e -> print("Error: $e") }
    }

    /**
     * Params: uid, result
     *
     * Loads the user's notifications, newest first.
     */
    fun getNotifications(uid: String, result: (List<AppNotification>) -> Unit) {
        db.collection(NOTIFICATIONS)
            .whereEqualTo("uid", uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val notifications = mutableListOf<AppNotification>()
                for (doc in snapshot.documents) {
                    val notification = doc.getString("notification")
                    if (notification != null) {
                        var time: Date? = null
                        val timestamp = doc.getTimestamp("time")
                        if (timestamp != null) {
                            time = timestamp.toDate()
                        }
                        notifications.add(AppNotification(doc.id, notification, time))
                    }
                }
                result(notifications.sortedByDescending { notification -> notification.time })
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(emptyList())
            }
    }

    /**
     * Params: uid, onNew (each notification added after listening starts)
     *
     * Listens for new notifications while the app is open, for the pop-up. Call remove() on the result to stop.
     */
    fun listenForNew(uid: String, onNew: (String) -> Unit): ListenerRegistration {
        var firstSnapshot = true
        return db.collection(NOTIFICATIONS)
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    print("Error: $e")
                    return@addSnapshotListener
                }
                if (snapshot == null) {
                    return@addSnapshotListener
                }
                // The first snapshot is the old notifications, so skip it
                if (firstSnapshot) {
                    firstSnapshot = false
                    return@addSnapshotListener
                }
                for (change in snapshot.documentChanges) {
                    if (change.type == DocumentChange.Type.ADDED) {
                        val notification = change.document.getString("notification")
                        if (notification != null) {
                            onNew(notification)
                        }
                    }
                }
            }
    }
}
