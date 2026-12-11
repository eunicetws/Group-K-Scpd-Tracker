package com.example.myapplication.ui.clubs

import com.example.myapplication.events.EventMedia

enum class ClubSort { NONE, POPULARITY, ALPHABETICAL }

object ClubRules {

    /**
     * Params: club, query
     *
     * True if the club's name contains the search text. Empty text keeps every club.
     */
    fun matchesName(club: Club, query: String): Boolean {
        return club.name.contains(query.trim(), ignoreCase = true)
    }

    /**
     * Params: club, joinedClubIds
     *
     * True if the user joined this club. With no joined clubs, no club matches.
     */
    fun isJoined(club: Club, joinedClubIds: Set<String>): Boolean {
        return joinedClubIds.contains(club.id)
    }

    /**
     * Params: club, categories (categories to keep)
     *
     * True if the club is in one of the categories. An empty set keeps every club.
     */
    fun isInCategories(club: Club, categories: Set<String>): Boolean {
        if (categories.isEmpty()) {
            return true
        }
        return categories.contains(club.category)
    }

    // The longest club description that can be saved
    const val MAX_DESCRIPTION_LENGTH = 1000

    /**
     * Params: description, logoUrl
     *
     * Checks the details a committee member edits on the club page. Returns the message to show, or null
     * if they can be saved. The logo is optional, but if one is given it must be a picked image (base64)
     * or a web link, which older clubs still have.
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
     * Params: text
     *
     * True if the text looks like base64: only letters, numbers, + and /, with at most two = at the end,
     * and a length that is a multiple of 4.
     */
    fun isBase64(text: String): Boolean {
        if (text.isEmpty() || text.length % 4 != 0) {
            return false
        }
        return Regex("^[A-Za-z0-9+/]+={0,2}$").matches(text)
    }
}
