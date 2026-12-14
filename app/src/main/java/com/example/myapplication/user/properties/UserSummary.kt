package com.example.myapplication.user.properties

/**
 * One user as listed on the admin's User management page.
 *
 * @property uid Id of the user, the Firestore document id.
 * @property name The user's name, or blank if it is not saved.
 * @property email The user's email, or blank if it is not saved.
 * @property studentId The student ID, or blank if it is not saved.
 * @property school The school ID, for example MCOMP, or blank.
 * @property course The course ID, for example MCOMP_1, or blank.
 * @property year The year of study, or null if it is not saved.
 * @property isAdmin True if the user's role is ADMIN.
 */
data class UserSummary(
    val uid: String,
    val name: String,
    val email: String,
    val studentId: String,
    val school: String,
    val course: String,
    val year: Int?,
    val isAdmin: Boolean
)
