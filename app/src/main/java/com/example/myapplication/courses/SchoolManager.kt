package com.example.myapplication.courses

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Represents a school.
 *
 * @property schoolID Unique identifier of the school.
 * @property schoolName Name of the school.
 * @property courses Courses offered by the school.
 * @property active Indicates whether the school is active.
 */
data class School(
    val schoolID: String,
    val schoolName: String,
    val courses: List<Course> = emptyList(),
    val active: Boolean = true
)

object SchoolManager {

    private const val COLLECTION: String = "schools"

    /**
     * Retrieves schools matching the specified active status filter.
     *
     * @param activeFilter School status filter:
     * - true for active schools only
     * - false for inactive schools only
     * - null for all schools
     * @return List of schools matching the filter.
     * @throws Exception If the Firestore query fails.
     */
    suspend fun getSchools(
        activeFilter: Boolean? = null
    ): List<School> {

        // Retrieve all school documents
        val snapshot = FirebaseFirestore.getInstance()
            .collection(COLLECTION)
            .get()
            .await()

        val schools = mutableListOf<School>()

        // Process each returned document
        for (doc in snapshot.documents) {

            val schoolName = doc.getString("schoolName")
            val active = doc.getBoolean("active") != false

            // Add matching schools to the result list
            if (
                schoolName != null &&
                (activeFilter == null || active == activeFilter)
            ) {
                schools.add(
                    School(
                        schoolID = doc.id,
                        schoolName = schoolName,
                        active = active
                    )
                )
            }
        }

        return schools
    }

    /**
     * Saves a list of schools to Firestore using a batch write.
     *
     * @param schools Schools to save.
     * @return Success message.
     * @throws Exception If the batch commit fails.
     */
    suspend fun saveSchools(
        schools: List<School>
    ): String {

        val db = FirebaseFirestore.getInstance()
        val batch = db.batch()

        // Add each school document to the batch
        for ((schoolID, schoolName, _, active) in schools) {

            val data = hashMapOf<String, Any>(
                "schoolName" to schoolName,
                "active" to active
            )

            batch.set(
                db.collection(COLLECTION).document(schoolID),
                data
            )
        }

        // Commit all changes and wait for completion
        batch.commit().await()

        return "Schools saved successfully"
    }
}
