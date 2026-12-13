package com.example.myapplication

/**
 * Functions that search and sort any list, shared by every page that needs them.
 *
 * Each function works for any type of item. The caller says which text or number of an item to use.
 */
object Filter {

    /**
     * Searches a list, ignoring capital letters.
     *
     * @param items The items to search.
     * @param query Search text. Empty text keeps every item.
     * @param fields Gives the texts of an item that the search looks in, for example its name and its ID.
     * @return The items where at least one of the texts contains the search text, in the order they were given.
     */
    fun <T> search(items: List<T>, query: String, fields: (T) -> List<String>): List<T> {
        val text = query.trim()
        if (text.isEmpty()) {
            return items
        }
        val result = mutableListOf<T>()
        for (item in items) {
            var found = false
            for (field in fields(item)) {
                if (field.contains(text, ignoreCase = true)) {
                    found = true
                }
            }
            if (found) {
                result.add(item)
            }
        }
        return result
    }

    /**
     * Sorts a list by a text, ignoring capital letters.
     *
     * @param items The items to sort.
     * @param aToZ True for A to Z, false for Z to A.
     * @param text Gives the text of an item that the list is sorted by, for example its name.
     * @return The sorted items.
     */
    fun <T> sortByText(items: List<T>, aToZ: Boolean, text: (T) -> String): List<T> {
        if (aToZ) {
            return items.sortedBy { item -> text(item).lowercase() }
        }
        return items.sortedByDescending { item -> text(item).lowercase() }
    }

    /**
     * Sorts a list by a number.
     *
     * @param items The items to sort.
     * @param highestFirst True to put the highest number first, false to put it last.
     * @param number Gives the number of an item that the list is sorted by, for example how many booked it.
     * @return The sorted items.
     */
    fun <T> sortByNumber(items: List<T>, highestFirst: Boolean, number: (T) -> Int): List<T> {
        if (highestFirst) {
            return items.sortedByDescending { item -> number(item) }
        }
        return items.sortedBy { item -> number(item) }
    }
}
