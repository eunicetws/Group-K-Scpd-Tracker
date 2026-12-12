package com.example.myapplication.notifications

import com.example.myapplication.notifications.properties.AppNotification
import com.example.myapplication.notifications.properties.NotificationRules
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Date

/**
 * Saves and loads the notifications shown on the Notification page, in the Firestore notifications collection.
 * Each notification is its own document with the user's id, the text and the time it was saved.
 *
 * @property NOTIFICATIONS Name of the Firestore collection that holds the notifications.
 */
object AppNotificationManager {

    private const val NOTIFICATIONS = "notifications"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    /**
     * Saves one notification for a user, for the Notification page. The time is given by the server.
     * If it cannot be saved nothing is shown.
     *
     * @param uid The id of the user.
     * @param notification What it says.
     */
    fun add(uid: String, notification: String) {
        val data = hashMapOf(
            "uid" to uid,
            "notification" to notification,
            "time" to FieldValue.serverTimestamp()
        )
        db.collection(NOTIFICATIONS).add(data)
            .addOnFailureListener { e -> print("Error: $e") }
    }

    /**
     * Loads a user's notifications, newest first. A document without text is skipped.
     *
     * @param uid The id of the user.
     * @param result Called with the notifications, or with an empty list if they could not be loaded.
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
                result(NotificationRules.newestFirst(notifications))
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(emptyList())
            }
    }

    /**
     * Listens for new notifications while the app is open, for the pop-up. The notifications that were already
     * saved when listening starts are skipped.
     *
     * @param uid The id of the user.
     * @param onNew Called with the text of each notification added after listening starts.
     * @return A function that stops listening.
     */
    fun listenForNew(uid: String, onNew: (String) -> Unit): () -> Unit {
        var firstSnapshot = true
        val listener = db.collection(NOTIFICATIONS)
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
        return { listener.remove() }
    }
}
