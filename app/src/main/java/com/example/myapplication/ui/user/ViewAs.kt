package com.example.myapplication.ui.user

import android.util.Log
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
import com.example.myapplication.login.authentication.AuthManager
import com.example.myapplication.clubs.Membership
import com.example.myapplication.clubs.MembershipManager
import com.example.myapplication.ui.components.Dropdown
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.SectionTitleStyle

/**
 * Params: role (the role now), clubId (the club now, for committee), modifier,
 * onRoleChange (the new role and club, once the server has agreed)
 *
 * The View As switch, Student or Committee, and the club picker for a committee member of more than one club.
 * It finds the clubs the user is committee of by itself and shows nothing if there are none, so a plain
 * student never sees it. Switching asks the server for a new session, the same as on the Profile page.
 * The page holding it shows its loading screen while onSwitchingChange says a switch is running.
 */
@Composable
fun ViewAsSection(
    role: Role,
    clubId: String?,
    onRoleChange: (Role, String?) -> Unit,
    modifier: Modifier = Modifier,
    onSwitchingChange: (Boolean) -> Unit = {}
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
    val switchTo: (Role, String?) -> Unit = { newRole, newClubId ->
        switching = true
        onSwitchingChange(true)
        message = ""
        AuthManager.switchRole(newRole, newClubId) { success, error ->
            switching = false
            onSwitchingChange(false)
            if (success) {
                Log.d("SwitchClub", "3. Saved club is " + AuthManager.currentClubId())
                onRoleChange(newRole, AuthManager.currentClubId())
            } else if (error != null) {
                message = error
            } else {
                message = "Could not switch role"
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
                val names = mutableListOf<String>()
                var selectedName = ""
                for (membership in committeeClubs) {
                    var name = clubNames[membership.clubId]
                    if (name == null) {
                        name = membership.clubId
                    }
                    names.add(name)
                    if (membership.clubId == clubId) {
                        selectedName = name
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Dropdown(
                    selected = selectedName,
                    options = names,
                    onSelect = { index ->
                        val pickedClubId = committeeClubs[index].clubId
                        Log.d("SwitchClub", "1. Picked " + pickedClubId + " while on " + clubId)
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

@Preview(showBackground = true)
@Composable
fun ViewAsSectionPreview() {
    MyApplicationTheme {
        ViewAsSection(role = Role.COMMITTEE, clubId = "music", onRoleChange = { _, _ -> })
    }
}
