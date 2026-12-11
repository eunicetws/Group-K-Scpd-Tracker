/*
 * Shared: small pieces used by the event pages of both students and committee.
 * Dividers, error text, label rows, buttons, and EventSummary (the top of an event's page).
 */
package com.example.myapplication.ui.events.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.R
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.Grey
import com.example.myapplication.ui.theme.LightGrey
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.Red
import com.example.myapplication.ui.theme.White
import com.example.myapplication.ui.theme.ButtonTextStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.LabelStyle
import com.example.myapplication.ui.theme.LabelWhiteStyle
import com.example.myapplication.ui.theme.PillButtonStyle
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.PageTitleStyle
import androidx.compose.ui.text.style.TextAlign
import com.example.myapplication.Format
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.clubs.properties.Club
import com.example.myapplication.ui.club.component.ClubLogo
import com.example.myapplication.events.properties.EventSession

internal val LABEL_WIDTH = 120.dp

internal const val LOWER_LABEL_WEIGHT = 1.2f

/**
 * A thick line between the parts of an event page.
 *
 * @param color The line's colour.
 */
@Composable
internal fun SectionDivider(color: Color = LightBlue) {
    HorizontalDivider(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        thickness = 3.dp,
        color = color
    )
}

/**
 * A red error under a box. Shows nothing if there is no error.
 *
 * @param error The error, or null for none.
 */
@Composable
internal fun ErrorText(error: String?) {
    if (error != null) {
        Text(
            error,
            style = ErrorStyle,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

/**
 * A row with a label on the left, its value on the right, and an error under the value.
 *
 * @param label The label, a colon is added after it.
 * @param error The error under the value, or null for none.
 * @param required Whether a red star is shown after the label.
 * @param content The value shown on the right.
 */
@Composable
internal fun DetailRow(
    label: String,
    error: String?,
    required: Boolean = false,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Row {
            Text(
                labelText(label, required),
                style = LabelStyle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .width(LABEL_WIDTH)
                    .alignByBaseline()
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .alignByBaseline()
            ) {
                content()
            }
        }
        Row {
            Spacer(Modifier.width(LABEL_WIDTH))
            ErrorText(error)
        }
    }
}

/**
 * Like DetailRow, but the label takes more of the width, for the form's longer labels such as Target Participants.
 *
 * @param label The label, a colon is added after it.
 * @param error The error under the value, or null for none.
 * @param required Whether a red star is shown after the label.
 * @param content The value shown on the right.
 */
@Composable
internal fun ClubViewRow(
    label: String,
    error: String?,
    required: Boolean = false,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                labelText(label, required),
                style = BodyStyle,
                modifier = Modifier.weight(LOWER_LABEL_WEIGHT)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp)
            ) {
                content()
            }
        }
        Row {
            Spacer(Modifier.weight(LOWER_LABEL_WEIGHT))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp)
            ) {
                ErrorText(error)
            }
        }
    }
}

/**
 * The club's initials in a navy circle with its name beside it. A blank name shows as "Your club".
 *
 * @param clubName The club's name.
 */
@Composable
internal fun ClubRow(clubName: String) {
    var name = clubName.trim()
    if (name.isEmpty()) {
        name = "Your club"
    }
    var initials = ""
    for (word in name.split(" ")) {
        if (word.isNotEmpty() && initials.length < 2) {
            initials += word.first().uppercase()
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Navy),
            contentAlignment = Alignment.Center
        ) {
            Text(initials, style = LabelWhiteStyle)
        }
        Spacer(Modifier.width(14.dp))
        Text(name, style = SectionTitleStyle)
    }
}

/**
 * A small cross that can be tapped, for taking something off.
 *
 * @param description What the cross takes off, read out by screen readers.
 * @param onClick Called when tapped.
 */
@Composable
internal fun CrossButton(description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.icon_cross),
            contentDescription = description,
            modifier = Modifier.size(14.dp),
            tint = Black
        )
    }
}

/**
 * A white rounded button with red text and a cross, for leaving or taking something away.
 *
 * @param text The button's text.
 * @param onClick Called when tapped.
 */
@Composable
internal fun RemoveButton(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.5.dp, Red),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = White,
            contentColor = Red
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.icon_cross),
            contentDescription = null,
            modifier = Modifier.size(12.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = ButtonTextStyle)
    }
}

/**
 * A white rounded button with an icon, for Add Poster, Add Date, the uploads and Change Image.
 *
 * @param text The button's text.
 * @param icon The icon shown before the text.
 * @param onClick Called when tapped.
 * @param enabled Whether it can be tapped, it turns grey when it can not.
 */
@Composable
internal fun AddButton(text: String, icon: Int, onClick: () -> Unit, enabled: Boolean = true) {
    var borderColor = Navy
    if (!enabled) {
        borderColor = LightGrey
    }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.5.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = White,
            contentColor = Black,
            disabledContainerColor = White,
            disabledContentColor = Grey
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = ButtonTextStyle)
    }
}

/**
 * A label with a colon after it, and a red star if it is required.
 *
 * @param label The label.
 * @param required Whether the red star is added.
 * @return The label ready to show.
 */
internal fun labelText(label: String, required: Boolean): AnnotatedString {
    return buildAnnotatedString {
        append("$label:")
        if (required) {
            withStyle(SpanStyle(color = Red)) {
                append(" *")
            }
        }
    }
}

/**
 * The app's light blue rounded button.
 *
 * @param text The button's text.
 * @param onClick Called when tapped.
 * @param icon An icon shown before the text, or null for none.
 * @param enabled Whether it can be tapped.
 */
@Composable
internal fun PillButton(text: String, onClick: () -> Unit, icon: Int? = null, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = LightBlue,
            contentColor = Black
        ),
        elevation = null,
        border = BorderStroke(1.5.dp, Navy),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp)
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = PillButtonStyle)
    }
}

/**
 * The top of an event's page, the same for students and committee: posters, title, club, date and time, venue,
 * Scpd and the description.
 *
 * @param event The event shown.
 * @param club The club holding the event, or null to leave the club out.
 * @param posters The event's posters.
 * @param posterIndex Which poster is shown.
 * @param onPosterIndexChange Called with the new poster when the arrows are used.
 * @param onPosterClick Called when the shown poster is tapped.
 * @param onClubClick Called when the club is tapped, or null if the club can't be tapped.
 */
@Composable
internal fun EventSummary(
    event: Event,
    club: Club?,
    posters: List<PosterUpload>,
    posterIndex: Int,
    onPosterIndexChange: (Int) -> Unit,
    onPosterClick: () -> Unit,
    onClubClick: ((Club) -> Unit)? = null
) {
    // Posters, title and club
    PosterCarousel(
        posters = posters,
        index = posterIndex,
        onIndexChange = onPosterIndexChange,
        onPosterClick = onPosterClick
    )
    Spacer(Modifier.height(20.dp))
    Text(event.title, style = PageTitleStyle, textAlign = TextAlign.Center)
    if (club != null) {
        Spacer(Modifier.height(12.dp))
        var clubModifier: Modifier = Modifier
        if (onClubClick != null) {
            clubModifier = Modifier.clickable { onClubClick(club) }
        }
        Row(modifier = clubModifier, verticalAlignment = Alignment.CenterVertically) {
            ClubLogo(club = club, size = 36)
            Spacer(Modifier.width(10.dp))
            Text(club.name, style = BodyStyle)
        }
    }

    SectionDivider()

    // Details
    DetailRow("Date, Time", null) {
        Column {
            for (session in eventSessions(event)) {
                Text(Format.formatSession(session), style = BodyStyle)
            }
        }
    }
    DetailRow("Venue", null) {
        Text(event.venue, style = BodyStyle)
    }
    DetailRow("Scpd", null) {
        Text(event.pointsRequested.toString(), style = BodyStyle)
    }

    SectionDivider()

    // Description
    var description = event.description
    var descriptionStyle = BodyStyle
    if (description.isBlank()) {
        description = "No description"
        descriptionStyle = HintStyle
    }
    Text(description, style = descriptionStyle, modifier = Modifier.fillMaxWidth())
}

/**
 * The event's dates. Older events have no dates list, so their start and end time are used.
 *
 * @param event The event shown.
 * @return The event's sessions, or one made from its start and end time.
 */
internal fun eventSessions(event: Event): List<EventSession> {
    if (event.sessions.isNotEmpty()) {
        return event.sessions
    }
    return listOf(EventSession(event.startTime, event.endTime))
}

@Preview(name = "Event summary and buttons", showBackground = true, heightDp = 900)
@Composable
private fun EventPiecesPreview() {
    MyApplicationTheme {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            EventSummary(
                event = Event(
                    id = "1",
                    clubId = "music",
                    title = "Music Festival",
                    startTime = 4102477200000L,
                    endTime = 4102484400000L,
                    venue = "F3C09",
                    pointsRequested = 3,
                    description = "Live bands and food stalls on the main field."
                ),
                club = Club(id = "music", name = "Music Club"),
                posters = emptyList(),
                posterIndex = 0,
                onPosterIndexChange = {},
                onPosterClick = {}
            )
            SectionDivider()
            DetailRow("Capacity", "Capacity must be between 0 and 500", required = true) {
                Text("600", style = BodyStyle)
            }
            ClubRow("Music Club")
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PillButton(text = "Sign Up", onClick = {})
                PillButton(text = "Full", onClick = {}, enabled = false)
                RemoveButton(text = "Cancel", onClick = {})
            }
        }
    }
}

