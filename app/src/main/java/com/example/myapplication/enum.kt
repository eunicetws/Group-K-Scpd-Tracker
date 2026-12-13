package com.example.myapplication

enum class Role(val label: String) {
    STUDENT("Student"),
    COMMITTEE("Committee")
}

/**
 * How a list of clubs or events is sorted. The clubs list offers Popularity and Alphabetical, and the
 * events See all page offers Popularity, Recent and Alphabetical.
 *
 * NONE         - In the order they were loaded.
 * POPULARITY   - Clubs by number of members, events by number of sign-ups.
 * ALPHABETICAL - Clubs by name, events by title, A to Z.
 * RECENT       - Events by how recently they were posted.
 */
enum class SortType { NONE, POPULARITY, ALPHABETICAL, RECENT }
