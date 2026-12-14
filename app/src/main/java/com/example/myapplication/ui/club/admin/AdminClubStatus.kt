/*
 * Admin: whether a club is active, with a button to change it, shown above the committee on the admin's club page.
 * Used by the admin Clubs tab in mainApp.
 */
package com.example.myapplication.ui.club.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.events.component.PillButton
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.Green
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Red
import com.example.myapplication.ui.theme.SectionTitleStyle

/**
 * The club's status and the button that changes it, after the admin confirms. Making a club active again removes
 * everyone from it, so the dialog says so.
 *
 * @param clubName The club's name, for the dialog.
 * @param isActive True if the club is active now.
 * @param onChange Called with the new status and a function to call with null when it was saved, or the message to
 * show when it was not.
 */
@Composable
fun AdminClubStatus(clubName: String, isActive: Boolean, onChange: (Boolean, (String?) -> Unit) -> Unit) {
    var confirming by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Status", style = SectionTitleStyle)
        Text(
            if (isActive) "Active" else "Inactive",
            style = BodyStyle,
            color = if (isActive) Green else Red
        )
        if (!isActive) {
            Text("Committee members of an inactive club can not use it as Committee.", style = HintStyle)
        }
        PillButton(
            text = if (saving) "Saving..." else if (isActive) "Make Inactive" else "Make Active",
            enabled = !saving,
            onClick = {
                error = null
                confirming = true
            }
        )
        val shown = error
        if (shown != null) {
            Text(shown, style = ErrorStyle)
        }
    }

    if (confirming) {
        val makeActive = !isActive
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(if (makeActive) "Make $clubName active?" else "Make $clubName inactive?") },
            text = {
                if (makeActive) {
                    Text(
                        "The club starts again with no committee and no members. Everyone who was in it is " +
                            "removed. Add a president afterwards with Add Committee."
                    )
                } else {
                    Text("Its committee members will not be able to use it as Committee until it is active again.")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    saving = true
                    onChange(makeActive) { problem ->
                        saving = false
                        error = problem
                    }
                }) { Text(if (makeActive) "Make Active" else "Make Inactive") }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text("Cancel") }
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
fun AdminClubStatusPreview() {
    MyApplicationTheme {
        AdminClubStatus(clubName = "Chess Club", isActive = false, onChange = { _, done -> done(null) })
    }
}
