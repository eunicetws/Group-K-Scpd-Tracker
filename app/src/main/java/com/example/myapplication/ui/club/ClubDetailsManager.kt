package com.example.myapplication.ui.clubs

import com.google.firebase.firestore.FirebaseFirestore

object ClubDetailsManager {

    private const val CLUBS = "clubs"

    /**
     * Params: clubId, description, logoUrl, result
     *
     * Saves the description and the logo link that a committee member edited on the club page.
     * A blank logo link takes the logo away, so the club shows its first letter again.
     */
    fun updateDetails(
        clubId: String,
        description: String,
        logoUrl: String,
        result: (Boolean, String?) -> Unit
    ) {
        val error = ClubRules.detailsError(description, logoUrl)
        if (error != null) {
            result(false, error)
            return
        }

        val changes = hashMapOf<String, Any>(
            "description" to description.trim(),
            "logoUrl" to logoUrl.trim()
        )
        FirebaseFirestore.getInstance().collection(CLUBS).document(clubId)
            .update(changes)
            .addOnSuccessListener { result(true, null) }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(false, e.message)
            }
    }
}
