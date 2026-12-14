/*
 * Shared: every event in one row, as large cards, with filter, sort and search by club.
 * Opened by See all on DiscoverPage, DraftPage, the club page and the profile.
 */
package com.example.myapplication.ui.events.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.myapplication.Filter
import com.example.myapplication.Format
import com.example.myapplication.R
import com.example.myapplication.SortType
import com.example.myapplication.clubs.properties.Club
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.properties.EventRules
import com.example.myapplication.events.properties.EventStatus
import com.example.myapplication.events.properties.PosterUpload
import com.example.myapplication.ui.club.component.ClubLogo
import com.example.myapplication.ui.components.HeaderBack
import com.example.myapplication.ui.components.SearchBar
import com.example.myapplication.ui.theme.BigTagStyle
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.MediumTagStyle
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.PageTitleStyle
import com.example.myapplication.ui.theme.SmallStyle
import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.White
import java.util.Date

val CLUB_CATEGORIES = listOf("Academic", "Sports", "Art and Wellness", "Religion")

/**
 * What a Discover row hands to its See all page.
 *
 * @param title The row's name, shown at the top.
 * @param events In the row's order.
 * @param filter The row's filter.
 * @param startJoinedOnly Whether Joined Clubs only is ticked at first.
 * @param startSort The sort chosen at first.
 * @param startPickedClubs The clubs ticked at first.
 */
data class SeeAllSection(
    val title: String,
    val events: List<Event>,
    val filter: (Event) -> Boolean,
    val startJoinedOnly: Boolean = false,
    val startSort: SortType = SortType.NONE,
    val startPickedClubs: Set<String> = emptySet()
)

/**
 * Shows every event of one Discover section going down, with search, a filter panel and sorting.
 *
 * @param title Section name.
 * @param events The events to show.
 * @param filter The section's filter from Discover.
 * @param clubs Every club by id, for logos and names.
 * @param posters The first poster of each event, by event id.
 * @param joinedClubIds The clubs the user is a member of.
 * @param modifier Layout changes from the caller.
 * @param startJoinedOnly Whether Joined Clubs only is ticked at first.
 * @param startSort The sort chosen at first.
 * @param startPickedClubs The clubs ticked at first.
 * @param onBack Called when Back is tapped.
 * @param onEventClick Called with the event that was tapped.
 */
@Composable
fun SeeAllEventsPage(
    title: String,
    events: List<Event>,
    filter: (Event) -> Boolean,
    clubs: Map<String, Club>,
    posters: Map<String, PosterUpload>,
    joinedClubIds: Set<String>,
    modifier: Modifier = Modifier,
    startJoinedOnly: Boolean = false,
    startSort: SortType = SortType.NONE,
    startPickedClubs: Set<String> = emptySet(),
    onBack: () -> Unit = {},
    onEventClick: (Event) -> Unit = {},
    // True on the approval pages, each event then says when it was created
    showCreated: Boolean = false
) {
    var query by remember { mutableStateOf("") }
    var showFilters by remember { mutableStateOf(false) }
    var joinedOnly by remember { mutableStateOf(startJoinedOnly) }
    var sort by remember { mutableStateOf(startSort) }
    var highestFirst by remember { mutableStateOf(true) }
    var clubQuery by remember { mutableStateOf("") }
    var pickedCategories by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pickedClubs by remember { mutableStateOf(startPickedClubs) }

    // Club id to category, for the category checkboxes
    val clubCategories = mutableMapOf<String, String>()
    for ((id, club) in clubs) {
        clubCategories[id] = club.category
    }

    // Keep the section's events, then apply search and filters
    var shown = mutableListOf<Event>()
    val matching = Filter.search(events, query) { event -> listOf(event.title, event.venue, event.description) }
    for (event in matching) {
        if (!filter(event)) {
            continue
        }
        if (joinedOnly && !EventRules.isFromJoinedClubs(event, joinedClubIds)) {
            continue
        }
        if (!EventRules.isInCategories(event, clubCategories, pickedCategories)) {
            continue
        }
        if (!EventRules.isFromClubs(event, pickedClubs)) {
            continue
        }
        shown.add(event)
    }

    // Sort
    if (sort == SortType.POPULARITY) {
        shown = Filter.sortByNumber(shown, highestFirst) { event -> event.bookedCount }.toMutableList()
    } else if (sort == SortType.RECENT) {
        shown = EventRules.sortByRecent(shown, highestFirst).toMutableList()
    } else if (sort == SortType.ALPHABETICAL) {
        shown = Filter.sortByText(shown, highestFirst) { event -> event.title }.toMutableList()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(White)
    ) {
        HeaderBack(onBackClick = onBack)

        // Search bar and filter button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SearchBar(
                query = query,
                onQueryChange = { newQuery -> query = newQuery },
                hint = "Search events",
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = { showFilters = !showFilters }) {
                Icon(Icons.Default.FilterList, contentDescription = "Filter", tint = Black)
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            // Event list
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(title, style = PageTitleStyle, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                if (shown.isEmpty()) {
                    Text("No events found", style = HintStyle)
                } else {
                    for (event in shown) {
                        EventListCard(
                            event = event,
                            club = clubs[event.clubId],
                            poster = posters[event.id],
                            showCreated = showCreated,
                            onClick = { onEventClick(event) }
                        )
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }

            // Filter panel on top of the list
            if (showFilters) {
                FilterPanel(
                    clubs = clubs,
                    joinedOnly = joinedOnly,
                    onJoinedOnlyChange = { checked -> joinedOnly = checked },
                    sort = sort,
                    onSortChange = { picked ->
                        sort = if (sort == picked) {
                            SortType.NONE
                        } else {
                            picked
                        }
                    },
                    highestFirst = highestFirst,
                    onFlipOrder = { highestFirst = !highestFirst },
                    clubQuery = clubQuery,
                    onClubQueryChange = { newQuery -> clubQuery = newQuery },
                    pickedCategories = pickedCategories,
                    onCategoryToggle = { category -> pickedCategories = toggle(pickedCategories, category) },
                    pickedClubs = pickedClubs,
                    onClubToggle = { clubId -> pickedClubs = toggle(pickedClubs, clubId) }
                )
            }
        }
    }
}

// A new set with the item added, or taken out if it was already there
private fun toggle(items: Set<String>, item: String): Set<String> {
    val updated = items.toMutableSet()
    if (updated.contains(item)) {
        updated.remove(item)
    } else {
        updated.add(item)
    }
    return updated
}

// One large poster with the event's name, club, Scpd and sign-ups under it
@Composable
private fun EventListCard(
    event: Event,
    club: Club?,
    poster: PosterUpload?,
    showCreated: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth(0.75f)
            .clickable { onClick() }
    ) {
        val posterShape = Modifier
            .fillMaxWidth()
            .aspectRatio(707f / 1000f)
            .clip(RoundedCornerShape(4.dp))
        EventPoster(title = event.title, poster = poster, modifier = posterShape, titlePadding = 12.dp)

        Spacer(Modifier.height(10.dp))

        // Event name
        Text(event.title, style = BigTagStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        if (showCreated) {
            Text("Created " + Format.formatTime(event.createdAt?.time), style = MediumTagStyle)
            Spacer(Modifier.height(8.dp))
        }

        // Club
        if (club != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClubLogo(club = club, size = 22)
                Spacer(Modifier.width(8.dp))
                Text(club.name, style = MediumTagStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(8.dp))
        }

        // Scpd, and sign-ups if there is a maximum
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(event.pointsRequested.toString() + " Scpd", style = MediumTagStyle, modifier = Modifier.weight(1f))
            if (event.capacity > 0) {
                Text(event.bookedCount.toString() + "/" + event.capacity, style = MediumTagStyle)
            }
        }
    }
}

/**
 * The panel opened by the filter button: Filter by, Sort by and Search by clubs.
 *
 * @param clubs Every club by id, for logos and names.
 * @param joinedOnly Whether only joined clubs' events are shown.
 * @param onJoinedOnlyChange Called with the new Joined Clubs only choice.
 * @param sort The chosen sort.
 * @param onSortChange Called with the new sort.
 * @param highestFirst Whether the sort goes highest first: most sign-ups, newest, or A to Z.
 * @param onFlipOrder Called when the order arrow is tapped.
 * @param clubQuery The text typed in the club search.
 * @param onClubQueryChange Called with the new club search text.
 * @param pickedCategories The categories ticked.
 * @param onCategoryToggle Called with a category to tick or untick.
 * @param pickedClubs The clubs ticked.
 * @param onClubToggle Called with a club id to tick or untick.
 */
@Composable
private fun FilterPanel(
    clubs: Map<String, Club>,
    joinedOnly: Boolean,
    onJoinedOnlyChange: (Boolean) -> Unit,
    sort: SortType,
    onSortChange: (SortType) -> Unit,
    highestFirst: Boolean,
    onFlipOrder: () -> Unit,
    clubQuery: String,
    onClubQueryChange: (String) -> Unit,
    pickedCategories: Set<String>,
    onCategoryToggle: (String) -> Unit,
    pickedClubs: Set<String>,
    onClubToggle: (String) -> Unit
) {
    // Clubs matching the club search and the ticked categories, by name
    val matchingClubs = mutableListOf<Club>()
    for (club in clubs.values) {
        val nameMatches = club.name.contains(clubQuery.trim(), ignoreCase = true)
        val categoryMatches = pickedCategories.isEmpty() || pickedCategories.contains(club.category)
        if (nameMatches && categoryMatches) {
            matchingClubs.add(club)
        }
    }
    val sortedClubs = matchingClubs.sortedBy { club -> club.name }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Filter by and Sort by
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
                .shadow(4.dp, RoundedCornerShape(8.dp))
                .background(LightBlue, RoundedCornerShape(8.dp))
                .padding(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Filter by", style = SmallTitleStyle)
                Spacer(Modifier.height(8.dp))
                CheckRow(text = "Joined Clubs only", checked = joinedOnly, onToggle = { onJoinedOnlyChange(!joinedOnly) })
            }
            VerticalDivider(modifier = Modifier.fillMaxHeight().padding(horizontal = 8.dp), color = White)
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Sort by", style = SmallTitleStyle)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        SortOption(text = "Popularity", selected = sort == SortType.POPULARITY, onClick = { onSortChange(SortType.POPULARITY) })
                        SortOption(text = "Recent", selected = sort == SortType.RECENT, onClick = { onSortChange(SortType.RECENT) })
                        SortOption(text = "Alphabetical", selected = sort == SortType.ALPHABETICAL, onClick = { onSortChange(SortType.ALPHABETICAL) })
                    }
                    IconButton(onClick = onFlipOrder) {
                        var arrow = Icons.Default.ArrowDownward
                        var description = "Most sign-ups, newest or A to Z first"
                        if (!highestFirst) {
                            arrow = Icons.Default.ArrowUpward
                            description = "Fewest sign-ups, oldest or Z to A first"
                        }
                        Icon(arrow, contentDescription = description, tint = Black, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Search by club
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(4.dp, RoundedCornerShape(8.dp))
                .background(LightBlue, RoundedCornerShape(8.dp))
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Search by", style = SmallTitleStyle)
            Spacer(Modifier.height(8.dp))
            SearchBar(
                query = clubQuery,
                onQueryChange = onClubQueryChange,
                hint = "Enter Club Name",
                modifier = Modifier.fillMaxWidth(0.8f),
                background = White,
                borderColor = Navy,
                height = 32.dp,
                textStyle = SmallStyle,
                hintStyle = SmallStyle
            )
            Spacer(Modifier.height(10.dp))

            // Category checkboxes
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (category in CLUB_CATEGORIES) {
                    CheckRow(
                        text = category,
                        checked = pickedCategories.contains(category),
                        onToggle = { onCategoryToggle(category) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = White, thickness = 2.dp)

            // Club checkboxes in two columns
            if (sortedClubs.isEmpty()) {
                Text("No clubs found", style = SmallStyle)
            } else {
                var index = 0
                while (index < sortedClubs.size) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        val left = sortedClubs[index]
                        CheckRow(
                            text = left.name,
                            checked = pickedClubs.contains(left.id),
                            onToggle = { onClubToggle(left.id) },
                            modifier = Modifier.weight(1f)
                        )
                        if (index + 1 < sortedClubs.size) {
                            val right = sortedClubs[index + 1]
                            CheckRow(
                                text = right.name,
                                checked = pickedClubs.contains(right.id),
                                onToggle = { onClubToggle(right.id) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    index += 2
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/**
 * A small navy checkbox with its label. Tapping either one toggles it.
 *
 * @param text The text shown.
 * @param checked Whether it is ticked.
 * @param onToggle Called when the box or its label is tapped.
 * @param modifier Layout changes from the caller.
 */
@Composable
internal fun CheckRow(text: String, checked: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.clickable { onToggle() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = Navy,
                    uncheckedColor = Navy,
                    checkmarkColor = White
                ),
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(text, style = SmallStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * One sort choice. The chosen one is bold.
 *
 * @param text The text shown.
 * @param selected Whether this is the chosen sort.
 * @param onClick Called when tapped.
 */
@Composable
internal fun SortOption(text: String, selected: Boolean, onClick: () -> Unit) {
    var style = SmallStyle
    if (selected) {
        style = SmallTitleStyle
    }
    Text(
        text,
        style = style,
        modifier = Modifier
            .clickable { onClick() }
            .padding(vertical = 4.dp)
    )
}

// Sample events for the preview
private fun sampleSeeAllEvents(now: Long): List<Event> {
    val hour = 60 * 60 * 1000L
    return listOf(
        Event(id = "1", clubId = "music", title = "Music Festival", startTime = now + 48 * hour, endTime = now + 51 * hour, bookedCount = 80, createdAt = Date(now - 2 * hour), status = EventStatus.APPROVED),
        Event(id = "2", clubId = "conspiracy", title = "Pick & Pray", startTime = now + 72 * hour, endTime = now + 74 * hour, bookedCount = 30, createdAt = Date(now - hour), status = EventStatus.APPROVED),
        Event(id = "3", clubId = "drama", title = "One Act Play Festival", startTime = now + 96 * hour, endTime = now + 99 * hour, bookedCount = 55, status = EventStatus.APPROVED)
    )
}

// Sample clubs for the preview
private fun sampleSeeAllClubs(): Map<String, Club> {
    val names = listOf(
        "music" to "Music Society",
        "conspiracy" to "Conspiracy Society",
        "drama" to "Literature and Drama Society",
        "sports" to "Badminton Club",
        "faith" to "Christian Fellowship"
    )
    val categories = mapOf("music" to "Art and Wellness", "conspiracy" to "Academic", "drama" to "Art and Wellness", "sports" to "Sports", "faith" to "Religion")
    val clubs = mutableMapOf<String, Club>()
    for ((id, name) in names) {
        var category = categories[id]
        if (category == null) {
            category = ""
        }
        clubs[id] = Club(id = id, name = name, category = category)
    }
    return clubs
}

@Preview(name = "See all events", showBackground = true, heightDp = 1400)
@Composable
fun SeeAllEventsPagePreview() {
    val context = LocalContext.current
    val righteous = ResourcesCompat.getFont(context, R.font.righteous)
    val now = System.currentTimeMillis()
    val posters = mapOf(
        "1" to samplePoster("MUSIC", Navy.toArgb(), LightBlue.toArgb(), righteous),
        "2" to samplePoster("PICK & PRAY", LightBlue.toArgb(), Navy.toArgb(), righteous)
    )
    MyApplicationTheme {
        SeeAllEventsPage(
            title = "Upcoming Events",
            events = sampleSeeAllEvents(now),
            filter = { event -> EventRules.isApproved(event) && EventRules.isUpcoming(event, now) },
            clubs = sampleSeeAllClubs(),
            posters = posters,
            joinedClubIds = setOf("music")
        )
    }
}
