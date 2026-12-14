package com.example.myapplication.user

import com.example.myapplication.user.properties.UserSummary
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Reads the users collection for the admin pages.
 *
 * @property USERS Name of the Firestore collection that holds the users.
 * @property ADMIN_ROLE The role value that marks an admin, set by hand in the Firebase console.
 */
object UserManager {

    private const val USERS = "users"
    private const val ADMIN_ROLE = "ADMIN"

    /**
     * Loads every user.
     *
     * @return The users, in the order Firestore gives them.
     * @throws Exception If the users can not be loaded.
     */
    suspend fun getUsers(): List<UserSummary> {
        val snapshot = FirebaseFirestore.getInstance().collection(USERS).get().await()
        val users = mutableListOf<UserSummary>()
        for (doc in snapshot.documents) {
            users.add(
                UserSummary(
                    uid = doc.id,
                    name = doc.getString("name") ?: "",
                    email = doc.getString("email") ?: "",
                    // Saved as a number for some users and as text for others
                    studentId = doc.get("student_id")?.toString() ?: "",
                    school = doc.getString("school") ?: "",
                    course = doc.getString("course") ?: "",
                    year = doc.getLong("year")?.toInt(),
                    isAdmin = doc.getString("role") == ADMIN_ROLE
                )
            )
        }
        return users
    }
}
