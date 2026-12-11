package com.example.myapplication.login.authentication

/**
 * Params: name, studentId, libraryNumber, year, scpdPoints, totalEvents, courseId, schoolId
 *
 * The details saved for one user in the users collection, as read by AuthManager.getUserDetails.
 * A value is null when it is not saved for this user. Points and total events are 0 when not saved.
 */
data class UserDetails(
    val name: String?,
    val studentId: String?,
    val libraryNumber: String?,
    val year: Long?,
    val scpdPoints: Long,
    val totalEvents: Long,
    val courseId: String?,
    val schoolId: String?
)
