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

    /**
     * Params: clubs, memberCounts (club id to number of members), mostFirst
     *
     * Sorts clubs by how many members they have. Clubs with no count have 0.
     */
    fun sortByPopularity(clubs: List<Club>, memberCounts: Map<String, Int>, mostFirst: Boolean): List<Club> {
        val counted = mutableListOf<Pair<Club, Int>>()
        for (club in clubs) {
            var count = memberCounts[club.id]
            if (count == null) {
                count = 0
            }
            counted.add(Pair(club, count))
        }
        var sorted = counted.sortedBy { pair -> pair.second }
        if (mostFirst) {
            sorted = counted.sortedByDescending { pair -> pair.second }
        }
        val result = mutableListOf<Club>()
        for (pair in sorted) {
            result.add(pair.first)
        }
        return result
    }

    // The longest club description that can be saved
    const val MAX_DESCRIPTION_LENGTH = 1000

    /**
     * Params: description, logoUrl
     *
     * Checks the details a committee member edits on the club page. Returns the message to show, or null
     * if they can be saved. The logo is optional, but if one is given it must be a web link.
     */
    fun detailsError(description: String, logoUrl: String): String? {
        if (description.trim().length > MAX_DESCRIPTION_LENGTH) {
            return "The description can be at most $MAX_DESCRIPTION_LENGTH characters"
        }
        val logo = logoUrl.trim()
        if (logo.isNotEmpty() && !EventMedia.isLink(logo)) {
            return "The logo must be a link starting with http:// or https://"
        }
        return null
    }

    /**
     * Params: clubs, aToZ (true for A to Z, false for Z to A)
     *
     * Sorts clubs by name, ignoring capital letters.
     */
    fun sortAlphabetically(clubs: List<Club>, aToZ: Boolean): List<Club> {
        if (aToZ) {
            return clubs.sortedBy { club -> club.name.lowercase() }
        }
        return clubs.sortedByDescending { club -> club.name.lowercase() }
    }
}
