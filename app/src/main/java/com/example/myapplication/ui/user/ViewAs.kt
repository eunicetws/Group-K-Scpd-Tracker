/*
 * The View As switch on a committee member's Club page.
 * Used by mainApp.
 */
package com.example.myapplication.ui.user

import com.example.myapplication.offline.OfflineCache
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.Role
import com.example.myapplication.clubs.Membership
import com.example.myapplication.clubs.MembershipManager
import com.example.myapplication.login.authentication.AuthManager
import com.example.myapplication.ui.components.Dropdown
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.user.ProfileRules

/**
 * The View As switch, Student or Committee, and the club picker for a committee member of more than one club.
 * It finds the clubs the user is committee and if none, it shows as plain student
 * Switching asks the server for a new session, the same as on the Profile page.
 *
 * @param role The role the user is acting as now.
 * @param clubId The club the committee member is acting for now.
 * @param onRoleChange Called with the new role and club, once the server has agreed.
 * @param modifier Layout changes from the caller.
 * @param onSwitchingChange Called with true while a switch is running, so the page holding it can show its loading
 * screen.
 */
@Composable
fun ViewAsSection(
    role: Role,
    clubId: String?,
    onRoleChange: (Role, String?) -> Unit,
    modifier: Modifier = Modifier,
    onSwitchingChange: (Boolean) -> Unit = {},
    // True without signal: the clubs saved on the phone are offered, and the switch is sent once online
    offline: Boolean = false
) {
    val inPreviewPane = LocalInspectionMode.current
    var committeeClubs by remember { mutableStateOf<List<Membership>>(emptyList()) }
    var clubNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var switching by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    // Clubs the user is committee of
    LaunchedEffect(Unit) {
        val user = AuthManager.currentUser
        if (inPreviewPane || user == null) {
            return@LaunchedEffect
        }
        if (offline) {
            val saved = OfflineCache.load(user.uid, null)
            committeeClubs = saved?.committeeClubs ?: emptyList()
            clubNames = saved?.clubs?.mapValues { it.value.name } ?: emptyMap()
            return@LaunchedEffect
        }
        try {
            val clubs = MembershipManager.getCommitteeClubs(user.uid)
            committeeClubs = clubs
            val clubIds = mutableListOf<String>()
            for (membership in clubs) {
                clubIds.add(membership.clubId)
            }
            clubNames = MembershipManager.getClubNames(clubIds)
        } catch (e: Exception) {
            print("Error: $e")
        }
    }

    // Ask the server for a new session with the role and club
    val switchTo: (Role, String?) -> Unit = switch@{ newRole, newClubId ->
        if (offline) {
            AuthManager.switchRoleOffline(newRole, newClubId)
            onRoleChange(newRole, newClubId)
            return@switch
        }
        switching = true
        onSwitchingChange(true)
        message = ""
        AuthManager.switchRole(newRole, newClubId) { success, error ->
            switching = false
            onSwitchingChange(false)
            if (success) {
                onRoleChange(newRole, AuthManager.currentClubId())
            } else {
                message = ProfileRules.switchMessage(error)
            }
        }
    }

    if (committeeClubs.isNotEmpty()) {
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("View As", style = SectionTitleStyle)
            Spacer(modifier = Modifier.height(10.dp))
            RoleSwitch(
                role = role,
                onRoleChange = { picked ->
                    if (picked != role && !switching) {
                        var pickedClubId: String? = null
                        if (picked == Role.COMMITTEE) {
                            pickedClubId = MembershipManager.pickClub(clubId, committeeClubs)
                        }
                        switchTo(picked, pickedClubId)
                    }
                }
            )

            // Pick the club, only when committee of more than one
            if (role == Role.COMMITTEE && committeeClubs.size > 1) {
                Spacer(modifier = Modifier.height(12.dp))
                Dropdown(
                    selected = ProfileRules.selectedClubName(committeeClubs, clubNames, clubId) ?: "",
                    options = ProfileRules.clubOptions(committeeClubs, clubNames),
                    onSelect = { index ->
                        val pickedClubId = committeeClubs[index].clubId
                        if (pickedClubId != clubId && !switching) {
                            switchTo(Role.COMMITTEE, pickedClubId)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(0.85f)
                )
            }

            if (message.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(message, style = ErrorStyle, textAlign = TextAlign.Center)
            }
        }
    }
}

/** The View As switch in the preview pane. It has no Firebase there, so it shows nothing. */
@Preview(showBackground = true)
@Composable
fun ViewAsSectionPreview() {
    MyApplicationTheme {
        ViewAsSection(role = Role.COMMITTEE, clubId = "music", onRoleChange = { _, _ -> })
    }
}
