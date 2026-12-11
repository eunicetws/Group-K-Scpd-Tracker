/*
 * Shared: a titled row of event poster cards that scrolls sideways, with a See all arrow.
 * Used by DiscoverPage (students) and DraftPage (committee).
 */
package com.example.myapplication.ui.events.component

import kotlinx.coroutines.launch
import com.example.myapplication.Filter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.myapplication.R
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.EventManager
import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.memberships.MembershipManager
import com.example.myapplication.ui.clubs.Club
import com.example.myapplication.ui.clubs.ClubLogo
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.components.HeaderDiscover
import com.example.myapplication.ui.events.component.EventPoster
import com.example.myapplication.ui.events.component.samplePoster
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.TagStyle
import com.example.myapplication.ui.theme.White
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * A titled row of event poster cards that scrolls sideways. Tapping the title opens See all.
 *
 * @param title The row's name, shown at the top.
 * @param events The events to pick from.
 * @param filter Which events belong in this row.
 * @param clubs Every club by id, for logos and names.
 * @param posters The first poster of each event, by event id.
 * @param modifier Layout changes from the caller.
 * @param emptyText Shown when no event belongs in the row.
 * @param onSeeAll Called when the title is tapped.
 * @param onEventClick Called with the event that was tapped.
 */
@Composable
fun EventRow(
    title: String,
    events: List<Event>,
    filter: (Event) -> Boolean,
    clubs: Map<String, Club>,
    posters: Map<String, PosterUpload>,
    modifier: Modifier = Modifier,
    emptyText: String = "No events yet",
    onSeeAll: () -> Unit = {},
    onEventClick: (Event) -> Unit = {}
) {
    val shown = mutableListOf<Event>()
    for (event in events) {
        if (filter(event)) {
            shown.add(event)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 20.dp)
                .clickable { onSeeAll() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = SectionTitleStyle, modifier = Modifier.weight(1f))
            Icon(
                painter = painterResource(R.drawable.icon_arrowdown),
                contentDescription = "See all " + title,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(-90f),
                tint = Black
            )
        }

        Spacer(Modifier.height(12.dp))

        if (shown.isEmpty()) {
            Text(emptyText, style = HintStyle)
        } else {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                for (event in shown) {
                    EventPosterCard(
                        event = event,
                        club = clubs[event.clubId],
                        poster = posters[event.id],
                        onClick = { onEventClick(event) }
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
        }
    }
}

// One small card: the poster, or the title on light blue, with the club's logo and name under it
@Composable
private fun EventPosterCard(event: Event, club: Club?, poster: PosterUpload?, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(130.dp)
            .clickable { onClick() }
    ) {
        val posterShape = Modifier
            .size(width = 130.dp, height = 180.dp)
            .clip(RoundedCornerShape(4.dp))
        EventPoster(title = event.title, poster = poster, modifier = posterShape)

        Spacer(Modifier.height(8.dp))

        if (club != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClubLogo(club = club, size = 24)
                Spacer(Modifier.width(6.dp))
                Text(club.name, style = TagStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Preview(name = "Event row", showBackground = true)
@Composable
private fun EventRowPreview() {
    val events = listOf(
        Event(id = "1", clubId = "music", title = "Jazz Night"),
        Event(id = "2", clubId = "music", title = "Music Festival"),
        Event(id = "3", clubId = "chess", title = "Chess Tournament")
    )
    val clubs = mapOf(
        "music" to Club(id = "music", name = "Music Club"),
        "chess" to Club(id = "chess", name = "Chess Society")
    )
    MyApplicationTheme {
        EventRow(
            title = "Popular Events",
            events = events,
            filter = { true },
            clubs = clubs,
            posters = emptyMap(),
            modifier = Modifier.padding(start = 20.dp, top = 20.dp)
        )
    }
}

@Preview(name = "Event row, empty", showBackground = true)
@Composable
private fun EventRowEmptyPreview() {
    MyApplicationTheme {
        EventRow(
            title = "Drafts",
            events = emptyList(),
            filter = { true },
            clubs = emptyMap(),
            posters = emptyMap(),
            modifier = Modifier.padding(20.dp),
            emptyText = "No drafts yet"
        )
    }
}

