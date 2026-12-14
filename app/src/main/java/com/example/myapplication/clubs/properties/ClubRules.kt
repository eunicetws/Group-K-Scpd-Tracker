package com.example.myapplication.clubs.properties
import com.example.myapplication.events.EventMedia

/**
 * Rules for clubs that do not need Firebase
 *
 * @property MAX_DESCRIPTION_LENGTH The longest club description that can be saved.
 * @property MAX_NAME_LENGTH The longest club name that can be saved.
 * @property CLUB_ID_PREFIX The start of every club's document id, followed by its number, for example club_3.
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

    const val MAX_NAME_LENGTH = 60

    /**
     * Checks the details of a new club that the admin adds: a name is required, and the description and image
     * follow the same rules as editing a club.
     *
     * @param name The club name that was typed.
     * @param description The description that was typed.
     * @param logoUrl The club image as base64 text, or blank for none.
     * @return The message to show, or null if the club can be added.
     */
    fun newClubError(name: String, description: String, logoUrl: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return "Enter the club name"
        }
        if (trimmed.length > MAX_NAME_LENGTH) {
            return "The club name can be at most $MAX_NAME_LENGTH characters"
        }
        return detailsError(description, logoUrl)
    }

    /**
     * Keeps the active or the inactive clubs, for the admin's clubs list. A club counts as active only when its
     * isActive field is true, the same as at login, so a club with no isActive field is inactive.
     *
     * @param clubs Every club.
     * @param activeFlags Each club's isActive field by its id. A club missing from the map is inactive.
     * @param showActive True to keep the active clubs, false to keep the inactive ones.
     * @return The clubs with that status, in the order given.
     */
    fun withStatus(clubs: List<Club>, activeFlags: Map<String, Boolean>, showActive: Boolean): List<Club> {
        val result = mutableListOf<Club>()
        for (club in clubs) {
            val active = activeFlags[club.id] == true
            if (active == showActive) {
                result.add(club)
            }
        }
        return result
    }

    const val CLUB_ID_PREFIX = "club_"

    /**
     * Works out the document id of a new club: the highest club number so far plus 1. Ids that do not end in a
     * number are left out, so a number is never used twice.
     *
     * @param clubIds The ids of every club so far.
     * @return The new id, for example club_4 after club_1, club_3 and music.
     */
    fun nextClubId(clubIds: Collection<String>): String {
        var highest = 0
        for (id in clubIds) {
            if (id.startsWith(CLUB_ID_PREFIX)) {
                val number = id.removePrefix(CLUB_ID_PREFIX).toIntOrNull()
                if (number != null && number > highest) {
                    highest = number
                }
            }
        }
        return CLUB_ID_PREFIX + (highest + 1)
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
