package com.example.myapplication.courses

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

/**
 * Represents a course offered by a school.
 *
 * @property courseID Unique identifier of the course.
 * @property courseName Name of the course.
 * @property schoolID ID of the school that offers the course.
 * @property active Indicates whether the course is active.
 */
data class Course(
    val courseID: String,
    val courseName: String,
    var schoolID: String,
    val active: Boolean = true
)


object CourseManager {

    private const val COLLECTION: String = "course"
    private const val SCHOOL_COLLECTION: String = "schools"

    /**
     * Retrieves courses matching the specified filters.
     *
     * @param schoolID School ID to filter by. Null retrieves courses from all schools.
     * @param activeFilter Active status filter. Null retrieves all courses.
     * @return List of matching courses.
     * @throws Exception If the Firestore query fails.
     */
    suspend fun getCourse(  // suspend allows function to pause while waiting for an asynchronous operation without blocking the thread
        schoolID: String? = null,
        activeFilter: Boolean? = null
    ): List<Course> {

        var query: Query = FirebaseFirestore.getInstance()
            .collection(COLLECTION)

        if (schoolID != null) {
            query = query.whereEqualTo("schoolID", schoolID)
        }

        val snapshot = query.get().await() //query result returned by the database.
        val courses = mutableListOf<Course>()
        for (doc in snapshot.documents) {

            val courseName = doc.getString("courseName")
            val schoolID = doc.getString("schoolID")
            val active = doc.getBoolean("active") != false

            if (courseName != null && schoolID != null) {

                if (activeFilter == null || active == activeFilter) {

                    courses.add(
                        Course(
                            doc.id,
                            courseName,
                            schoolID,
                            active
                        )
                    )
                }
            }
        }

        return courses
    }

    /**
     * Retrieves the school associated with the specified course.
     *
     * @param course Course whose school information is required.
     * @return The corresponding School object.
     * @throws Exception If the school does not exist or the Firestore request fails.
     */
    suspend fun getCourseSchool(course: Course): School {

        val doc = FirebaseFirestore.getInstance()
            .collection(SCHOOL_COLLECTION)
            .document(course.schoolID)
            .get()
            .await()

        val schoolName = doc.getString("schoolName")

        if (!doc.exists() || schoolName == null) {
            throw Exception("School ${course.schoolID} not found")
        }

        return School(
            doc.id,
            schoolName
        )
    }

    /**
     * Generates the next available course ID for a school.
     *
     * Course IDs follow the format `SchoolID_Number`
     * (e.g. `MCOMP_1`, `MCOMP_2`, `MCOMP_3`).
     *
     * The function finds the highest existing course number for the
     * specified school and returns the next sequential ID.
     *
     * @param courses List of existing courses belonging to the school.
     * @param schoolID School ID used as the course ID prefix.
     * @return The next available course ID.
     */
    internal fun nextCourseID(courses: List<Course>, schoolID: String): String {
        val prefix = schoolID + "_"
        var max = 0

        for ((courseID) in courses) {
            if (courseID.startsWith(prefix)) {
                val numT = courseID.removePrefix(prefix)
                val num = numT.toIntOrNull()
                if (num != null && num > max) {
                    max = num
                }
            }
        }

        return prefix + (max + 1)
    }

    /**
     * Saves a new course for the specified school.
     *
     * @param schoolID School ID to associate with the new course.
     * @param courseName Name of the course to create.
     * @return The ID of the newly created course.
     * @throws Exception If validation fails or the Firestore operation fails.
     */
    suspend fun saveCourse(
        schoolID: String,
        courseName: String
    ): String {

        // Validate input
        if (schoolID.isBlank() || courseName.isBlank()) {
            throw Exception("Enter a school and course name")
        }

        // Retrieve all courses for the specified school
        val allCourses = getCourse(
            schoolID = schoolID,
            activeFilter = null
        )

        // Generate the next course ID
        val newID = nextCourseID(allCourses, schoolID)

        // Prepare course data for Firestore
        val data = hashMapOf(
            "courseName" to courseName.trim(),
            "schoolID" to schoolID,
            "active" to true
        )

        // Save the course document
        FirebaseFirestore.getInstance()
            .collection(COLLECTION)
            .document(newID)
            .set(data)
            .await()

        // Return the newly created course ID
        return newID
    }


}
