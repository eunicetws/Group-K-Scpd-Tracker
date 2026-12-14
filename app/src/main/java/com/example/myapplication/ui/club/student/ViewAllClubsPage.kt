/*
 * Student: the Clubs tab, every club with search, categories, Joined Clubs and sorting.
 * Used by mainApp for the student Clubs tab.
 */
package com.example.myapplication.ui.club.student

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.Filter
import com.example.myapplication.SortType
import com.example.myapplication.clubs.properties.Club
import com.example.myapplication.clubs.properties.ClubRules
import com.example.myapplication.ui.club.component.ClubLogo
import com.example.myapplication.ui.components.Header
import com.example.myapplication.ui.components.SearchBar
import com.example.myapplication.ui.events.component.CLUB_CATEGORIES
import com.example.myapplication.ui.events.component.CheckRow
import com.example.myapplication.ui.events.component.SortOption
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.White

/**
 * The Clubs tab: every club in a grid, with a search box and a filter panel for Joined Clubs, sorting and
 * categories. Tapping a club opens its page.
 *
 * @param clubs Every club.
 * @param isLoading True while the clubs load, which shows a loading spinner instead of the grid.
 * @param onClubClick Called with the club that was tapped.
 * @param joinedClubIds Ids of the clubs the user joined, for Joined Clubs.
 * @param memberCounts Number of members of each club, by club id, for sorting by popularity.
 * @param title The title above the grid.
 * @param belowSearch Shown below the search box, for example the admin's Active and Inactive switch.
 */
@Composable
fun ViewAllClubsPage(
    clubs: List<Club>,
    isLoading: Boolean = false,
    onClubClick: (Club) -> Unit,
    joinedClubIds: Set<String> = emptySet(),
    memberCounts: Map<String, Int> = emptyMap(),
    title: String = "Clubs & Society",
    belowSearch: @Composable () -> Unit = {}
) {
    //Search, filter and sort state
    var query by remember { mutableStateOf("") }
    var showFilters by remember { mutableStateOf(false) }
    var joinedOnly by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf(SortType.NONE) }
    var highestFirst by remember { mutableStateOf(true) }
    var pickedCategories by remember { mutableStateOf<Set<String>>(emptySet()) }

    //Keep clubs matching the search and filters
    var filtered = mutableListOf<Club>()
    for (club in clubs) {
        if (!ClubRules.matchesName(club, query)) {
            continue
        }
        if (joinedOnly && !ClubRules.isJoined(club, joinedClubIds)) {
            continue
        }
        if (!ClubRules.isInCategories(club, pickedCategories)) {
            continue
        }
        filtered.add(club)
    }

    //Sort
    if (sort == SortType.POPULARITY) {
        filtered = Filter.sortByNumber(filtered, highestFirst) { club -> memberCounts.getOrElse(club.id) { 0 } }.toMutableList()
    } else if (sort == SortType.ALPHABETICAL) {
        filtered = Filter.sortByText(filtered, highestFirst) { club -> club.name }.toMutableList()
    }

    //Screen layout
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(White)
    ) {
        //Top app header
        Header(title = "Clubs & Society")

        //Search bar and filter button row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SearchBar(
                query = query,
                onQueryChange = { newQuery -> query = newQuery },
                hint = "Search clubs",
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = { showFilters = !showFilters }) {
                Icon(Icons.Default.FilterList, contentDescription = "Filter", tint = Black)
            }
        }
        belowSearch()

        //Title and clubs, with the filter panel on top when open
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(Modifier.fillMaxSize()) {
                //Page section title
                Text(
                    title,
                    style = SectionTitleStyle,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 16.dp)
                )

                //Loading spinner, empty message, or the club grid
                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Navy)
                    }
                } else if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No clubs found", style = HintStyle)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(filtered, key = { club -> club.id }) { club ->
                            ClubGridItem(club, onClick = { onClubClick(club) })
                        }
                    }
                }
            }

            if (showFilters) {
                ClubFilterPanel(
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
                    pickedCategories = pickedCategories,
                    onCategoryToggle = { category ->
                        val updated = pickedCategories.toMutableSet()
                        if (updated.contains(category)) {
                            updated.remove(category)
                        } else {
                            updated.add(category)
                        }
                        pickedCategories = updated
                    }
                )
            }
        }
    }
}

/**
 * The panel opened by the filter button: Filter by, Sort by and Search by category.
 *
 * @param joinedOnly True when only the clubs the user joined are shown.
 * @param onJoinedOnlyChange Called with the new Joined Clubs setting.
 * @param sort How the clubs are sorted.
 * @param onSortChange Called with the new sort.
 * @param highestFirst True for most members first, or A to Z.
 * @param onFlipOrder Called when the order button is tapped.
 * @param pickedCategories The categories that are ticked.
 * @param onCategoryToggle Called with a category that was ticked or unticked.
 */
@Composable
private fun ClubFilterPanel(
    joinedOnly: Boolean,
    onJoinedOnlyChange: (Boolean) -> Unit,
    sort: SortType,
    onSortChange: (SortType) -> Unit,
    highestFirst: Boolean,
    onFlipOrder: () -> Unit,
    pickedCategories: Set<String>,
    onCategoryToggle: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .shadow(4.dp, RoundedCornerShape(8.dp))
            .background(LightBlue, RoundedCornerShape(8.dp))
            .padding(12.dp)
    ) {
        //Filter by and Sort by
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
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
                        SortOption(text = "Alphabetical", selected = sort == SortType.ALPHABETICAL, onClick = { onSortChange(SortType.ALPHABETICAL) })
                    }
                    IconButton(onClick = onFlipOrder) {
                        var arrow = Icons.Default.ArrowDownward
                        var description = "Most members or A to Z first"
                        if (!highestFirst) {
                            arrow = Icons.Default.ArrowUpward
                            description = "Fewest members or Z to A first"
                        }
                        Icon(arrow, contentDescription = description, tint = Black, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = White, thickness = 2.dp)

        //Search by category
        Text("Search by", style = SmallTitleStyle, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(8.dp))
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
    }
}

/**
 * One club in the grid, its logo with its name under it.
 *
 * @param club The club.
 * @param onClick Called when the club is tapped, which opens its page.
 */
@Composable
private fun ClubGridItem(club: Club, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        ClubLogo(club, size = 100)
        Spacer(Modifier.height(10.dp))
        Text(
            club.name,
            style = SmallTitleStyle,
            textAlign = TextAlign.Center
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
fun ViewAllClubsPreview() {
    MyApplicationTheme {
        ViewAllClubsPage(
            clubs = listOf(
                Club("club1", "Music Society", "Music for everyone"),
                Club("club2", "Youth Entrepreneur Society", "Build your own business"),
                Club("club3", "Literature and Drama Society", "Stories on and off stage"),
                Club("club4", "Conspiracy Society", "Question everything"),
                Club("club5", "Computer Science Society", "We don't code, we build"),
                Club("club6", "Writers Society", "Write it down")
            ),
            onClubClick = {}
        )
    }
}

@Preview(name = "No clubs", showBackground = true, heightDp = 800)
@Composable
fun ViewAllClubsEmptyPreview() {
    MyApplicationTheme {
        ViewAllClubsPage(clubs = emptyList(), onClubClick = {})
    }
}

@Preview(name = "Loading", showBackground = true, heightDp = 800)
@Composable
fun ViewAllClubsLoadingPreview() {
    MyApplicationTheme {
        ViewAllClubsPage(clubs = emptyList(), isLoading = true, onClubClick = {})
    }
}
