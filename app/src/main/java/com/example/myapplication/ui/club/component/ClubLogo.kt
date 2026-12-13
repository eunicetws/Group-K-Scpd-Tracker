/*
 * Shared: the club's image in a circle, or the first letter of its name when there is no image.
 * Used by the club pages and the event pages.
 */
package com.example.myapplication.ui.club.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.tooling.preview.Preview
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.clubs.properties.Club
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.example.myapplication.events.EventMedia
import com.example.myapplication.ui.theme.LabelWhiteStyle
import com.example.myapplication.ui.theme.Navy

/**
 * The club's picture cropped into a circle. Works with a link or base64 text in logoUrl.
 * Shows the club's first letter when there is no picture, while it loads, or if it can not load.
 *
 * @param club The club.
 * @param size Width and height of the circle, in dp.
 * @param modifier Modifier for the circle's layout.
 */
@Composable
fun ClubLogo(club: Club, size: Int, modifier: Modifier = Modifier) {
    val circle = modifier.size(size.dp).clip(CircleShape)
    val logo = club.logoUrl.trim()

    // No picture saved
    if (logo.isEmpty()) {
        ClubInitial(club, circle)
        return
    }

    // A link: load it from the internet
    if (EventMedia.isLink(logo)) {
        SubcomposeAsyncImage(
            model = logo,
            contentDescription = club.name,
            contentScale = ContentScale.Crop,
            modifier = circle,
            loading = { ClubInitial(club, Modifier.size(size.dp)) },
            error = { ClubInitial(club, Modifier.size(size.dp)) }
        )
        return
    }

    // Base64 text: turn it back into a picture
    val bitmap = remember(logo) { EventMedia.decodeBase64Image(logo) }
    if (bitmap == null) {
        ClubInitial(club, circle)
    } else {
        Image(
            bitmap = bitmap,
            contentDescription = club.name,
            contentScale = ContentScale.Crop,
            modifier = circle
        )
    }
}

/**
 * A navy circle with the club's first letter, or ? when the club has no name.
 *
 * @param club The club.
 * @param modifier Modifier for the circle's size and layout.
 */
@Composable
private fun ClubInitial(club: Club, modifier: Modifier) {
    Box(
        modifier = modifier.background(Navy),
        contentAlignment = Alignment.Center
    ) {
        var initial = "?"
        if (club.name.isNotEmpty()) {
            initial = club.name.substring(0, 1).uppercase()
        }
        Text(text = initial, style = LabelWhiteStyle)
    }
}

@Preview(name = "No image", showBackground = true)
@Composable
fun ClubLogoPreview() {
    MyApplicationTheme {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ClubLogo(club = Club(id = "music", name = "Music Society"), size = 40)
            ClubLogo(club = Club(id = "chess", name = "Chess Club"), size = 80)
            ClubLogo(club = Club(id = "film", name = "Film Society"), size = 160)
        }
    }
}

// Text that is not a link and not a picture shows the first letter instead
@Preview(name = "Image that cannot load", showBackground = true)
@Composable
fun ClubLogoBrokenPreview() {
    MyApplicationTheme {
        ClubLogo(club = Club(id = "music", name = "Music Society", logoUrl = "not an image"), size = 80)
    }
}
