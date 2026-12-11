package com.example.myapplication.clubs.properties
import com.google.firebase.firestore.DocumentId

/**
 * Represents a club, as saved in the clubs' collection.
 *
 * @property id id of the club, the Firestore document id.
 * @property name Name of the club.
 * @property description What the club is about, written by its president.
 * @property logoUrl The club image: base64 text for an image picked on the club edit page, or a web link for
 * older clubs. Blank when the club has no image, and the first letter of the name is shown instead.
 * @property category The club's category, for example Sports, used by the clubs list filter.
 */
data class Club(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val logoUrl: String = "",
    val category: String = ""
)
