package com.example.myapplication.ui.clubs

import com.example.myapplication.Filter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.ui.draw.shadow
import com.example.myapplication.ui.components.Header
import com.example.myapplication.ui.events.component.CLUB_CATEGORIES
import com.example.myapplication.ui.events.component.CheckRow
import com.example.myapplication.ui.events.component.SortOption
import com.example.myapplication.ui.components.SearchBar
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.White

//View all clubs page
@Composable
fun ViewAllClubsPage(
    clubs: List<Club>,
    isLoading: Boolean = false,
    onClubClick: (Club) -> Unit,
    joinedClubIds: Set<String> = emptySet(),
    memberCounts: Map<String, Int> = emptyMap()
) {
    //Search, filter and sort state
    var query by remember { mutableStateOf("") }
    var showFilters by remember { mutableStateOf(false) }
    var joinedOnly by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf(ClubSort.NONE) }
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
    if (sort == ClubSort.POPULARITY) {
        filtered = Filter.sortByNumber(filtered, highestFirst) { club -> memberCounts.getOrElse(club.id) { 0 } }.toMutableList()
    } else if (sort == ClubSort.ALPHABETICAL) {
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

        //Title and clubs, with the filter panel on top when open
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(Modifier.fillMaxSize()) {
                //Page section title
                Text(
                    "Clubs & Society",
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
                        if (sort == picked) {
                            sort = ClubSort.NONE
                        } else {
                            sort = picked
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
 * Params: joinedOnly, onJoinedOnlyChange, sort, onSortChange, highestFirst (most members or A to Z first),
 * onFlipOrder, pickedCategories, onCategoryToggle
 *
 * The panel opened by the filter button: Filter by, Sort by and Search by category.
 */
@Composable
private fun ClubFilterPanel(
    joinedOnly: Boolean,
    onJoinedOnlyChange: (Boolean) -> Unit,
    sort: ClubSort,
    onSortChange: (ClubSort) -> Unit,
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
                        SortOption(text = "Popularity", selected = sort == ClubSort.POPULARITY, onClick = { onSortChange(ClubSort.POPULARITY) })
                        SortOption(text = "Alphabetical", selected = sort == ClubSort.ALPHABETICAL, onClick = { onSortChange(ClubSort.ALPHABETICAL) })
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

//Each club with logo and name, when clicked, it opens clubs details page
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

//Preview for testing the UI easily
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
