package com.example.myapplication.ui.clubs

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
 * Params: club, size, modifier
 *
 * The club's picture cropped into a circle. Works with a link or base64 text in logoUrl.
 * Shows the club's first letter when there is no picture, while it loads, or if it cannot load.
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
 * Params: club, modifier
 *
 * A navy circle with the club's first letter.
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
