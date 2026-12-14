package com.example.myapplication.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.White

//The 5 tabs discover, calendar, scan, clubs and profile
enum class AppTab(val label: String, val icon: Int) {
    Discover("Discover", R.drawable.icon_home),
    Calendar("Calendar", R.drawable.icon_calander),
    Scan("Scan QR", R.drawable.icon_scan),
    Clubs("Clubs & Society", R.drawable.icon_clubs),
    Profile("Profile", R.drawable.icon_profile)
}

//the bar at the bottom, mainApp.kt decides which page to show
@Composable
fun NavigationBar(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Navy)
            .navigationBarsPadding()   // keeps it above the phone's naviagtion bar
            .height(64.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        for (tab in AppTab.entries) {
            var iconSize = 32.dp
            if (tab == AppTab.Scan) {
                iconSize = 26.dp
            }
            TabButton(
                label = tab.label,
                icon = tab.icon,
                iconSize = iconSize,
                isSelected = tab == selected,
                onClick = { onSelect(tab) }
            )
        }
    }
}

//The 5 tabs a committee member sees: events, calendar, committee and members, statistics and club
enum class CommitteeTab(val label: String, val icon: Int) {
    Events("Events", R.drawable.icon_document_edit),
    Calendar("Calendar", R.drawable.icon_calander_edit),
    Members("Committee & Members", R.drawable.icon_members),
    Statistics("Statistics", R.drawable.icon_statistics),
    Club("Club", R.drawable.icon_clubs)
}

//the bar at the bottom for committee, mainApp.kt decides which page to show
@Composable
fun CommitteeNavigationBar(
    selected: CommitteeTab,
    onSelect: (CommitteeTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Navy)
            .navigationBarsPadding()
            .height(64.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        for (tab in CommitteeTab.entries) {
            TabButton(
                label = tab.label,
                icon = tab.icon,
                iconSize = 32.dp,
                isSelected = tab == selected,
                onClick = { onSelect(tab) }
            )
        }
    }
}

//The 4 tabs of an approved event: its details, attendance, sign-ups and participants, and statistics
enum class EventTab(val label: String, val icon: Int) {
    Details("Event details", R.drawable.icon_info),
    Attendance("Attendance", R.drawable.icon_scan),
    People("Sign-ups and participants", R.drawable.icon_members),
    Statistics("Event statistics", R.drawable.icon_statistics)
}

//the bar at the bottom of an approved event, it takes the place of the committee bar while the event is open
@Composable
fun EventNavigationBar(
    selected: EventTab,
    onSelect: (EventTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Navy)
            .navigationBarsPadding()
            .height(64.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        for (tab in EventTab.entries) {
            var iconSize = 32.dp
            if (tab == EventTab.Attendance) {
                iconSize = 26.dp
            }
            TabButton(
                label = tab.label,
                icon = tab.icon,
                iconSize = iconSize,
                isSelected = tab == selected,
                onClick = { onSelect(tab) }
            )
        }
    }
}

//The 4 tabs an admin sees: event approval, clubs, user management, and schools and courses
enum class AdminTab(val label: String, val icon: Int) {
    Events("Event approval", R.drawable.icon_document_edit),
    Clubs("Clubs", R.drawable.icon_clubs),
    Users("User management", R.drawable.icon_members),
    Schools("Schools and courses", R.drawable.icon_document_add)
}

//the bar at the bottom for admins, mainApp.kt decides which page to show
@Composable
fun AdminNavigationBar(
    selected: AdminTab,
    onSelect: (AdminTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Navy)
            .navigationBarsPadding()
            .height(64.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        for (tab in AdminTab.entries) {
            TabButton(
                label = tab.label,
                icon = tab.icon,
                iconSize = 32.dp,
                isSelected = tab == selected,
                onClick = { onSelect(tab) }
            )
        }
    }
}

/**
 * Lets a page opened inside the committee app hide the committee bar while it is open. It is called with
 * true when the page appears and false when it goes, and does nothing where there is no committee bar.
 */
val LocalHideCommitteeFooter = staticCompositionLocalOf<(Boolean) -> Unit> { { } }

@Composable
private fun TabButton(label: String, icon: Int, iconSize: Dp, isSelected: Boolean, onClick: () -> Unit) {
    var circle = Modifier
        .size(44.dp)
        .clip(CircleShape)
    var iconColor = White
    if (isSelected) {
        circle = circle.background(White)
        iconColor = Navy
    }

    Box(
        modifier = circle.clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = label,
            modifier = Modifier.size(iconSize),
            tint = iconColor
        )
    }
}

@Preview
@Composable
fun NavigationBarPreview() {
    NavigationBar(selected = AppTab.Clubs, onSelect = {})
}

@Preview
@Composable
fun CommitteeNavigationBarPreview() {
    CommitteeNavigationBar(selected = CommitteeTab.Events, onSelect = {})
}

@Preview
@Composable
fun AdminNavigationBarPreview() {
    AdminNavigationBar(selected = AdminTab.Events, onSelect = {})
}
