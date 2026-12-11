package com.example.myapplication.clubs.properties
import com.example.myapplication.events.EventMedia

/**
 * Rules for clubs that do not need Firebase
 *
 * @property MAX_DESCRIPTION_LENGTH The longest club description that can be saved.
 */
object ClubRules {

    /**
     * Checks whether a club's name matches the search.
     *
     * @param club The club.
     * @param query What was typed in the search box.
     * @return True if the club's name contains the search text, ignoring capitals. Empty text keeps every club.
     */
    fun matchesName(club: Club, query: String): Boolean {
        return club.name.contains(query.trim(), ignoreCase = true)
    }

    /**
     * Checks whether the user joined a club.
     *
     * @param club The club.
     * @param joinedClubIds Ids of the clubs the user joined.
     * @return True if the user joined this club. With no joined clubs, no club matches.
     */
    fun isJoined(club: Club, joinedClubIds: Set<String>): Boolean {
        return joinedClubIds.contains(club.id)
    }

    /**
     * Checks whether a club is in one of the picked categories.
     *
     * @param club The club.
     * @param categories The categories to keep.
     * @return True if the club is in one of the categories. An empty set keeps every club.
     */
    fun isInCategories(club: Club, categories: Set<String>): Boolean {
        return categories.isEmpty() || categories.contains(club.category)
    }

    const val MAX_DESCRIPTION_LENGTH = 1000

    /**
     * Checks the details the president edits on the club edit page. The logo is optional, but if one is given
     * it must be a picked image (base64) or a web link, which older clubs still have.
     *
     * @param description The description that was typed.
     * @param logoUrl The club image as base64 text or a web link, or blank for none.
     * @return The message to show, or null if the details can be saved.
     */
    fun detailsError(description: String, logoUrl: String): String? {
        if (description.trim().length > MAX_DESCRIPTION_LENGTH) {
            return "The description can be at most $MAX_DESCRIPTION_LENGTH characters"
        }
        val logo = logoUrl.trim()
        if (logo.isNotEmpty() && !EventMedia.isLink(logo) && !isBase64(logo)) {
            return "The logo must be an image or a link starting with http:// or https://"
        }
        return null
    }

    /**
     * Checks whether text looks like base64: only letters, numbers, + and /, with at most two = at the end,
     * and a length that is a multiple of 4.
     *
     * @param text The text to check.
     * @return True if it looks like base64.
     */
    fun isBase64(text: String): Boolean {
        return !(text.isEmpty() || text.length % 4 != 0) && Regex("^[A-Za-z0-9+/]+={0,2}$").matches(text)
    }
}
