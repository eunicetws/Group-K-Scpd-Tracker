/*
 * Used wherever one page is opened from another, so only the newest page is on screen.
 */
package com.example.myapplication.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout

/**
 * Takes a page off the screen without forgetting it: it is not drawn and can not be tapped, but keeps its scroll
 * position and what it loaded, so going back returns to the same place.
 *
 * @param hidden True while another page is shown in its place.
 */
fun Modifier.hiddenWhen(hidden: Boolean): Modifier = layout { measurable, constraints ->
    val page = measurable.measure(constraints)
    layout(page.width, page.height) {
        if (!hidden) {
            page.place(0, 0)
        }
    }
}
