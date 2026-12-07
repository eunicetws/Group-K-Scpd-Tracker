package com.example.myapplication.ui.clubs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.components.HeaderBack
import com.example.myapplication.ui.events.component.PillButton
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.White

/**
 * Params: club (the club being edited), modifier, onBack, onSaved
 *
 * The page where a committee member of the club edits its description and its logo link. The club name
 * cannot be changed here. Save checks the details, saves them and then calls onSaved.
 */
@Composable
fun ClubEditPage(
    club: Club,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onSaved: () -> Unit = {}
) {
    var description by remember { mutableStateOf(club.description) }
    var logoUrl by remember { mutableStateOf(club.logoUrl) }
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(White)
    ) {
        HeaderBack(onBackClick = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Text(club.name, style = SectionTitleStyle, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))

            Text("Description", style = BodyStyle, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { text ->
                    description = text
                    message = null
                },
                minLines = 5,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                description.trim().length.toString() + " / " + ClubRules.MAX_DESCRIPTION_LENGTH,
                style = HintStyle,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            Text("Logo link", style = BodyStyle, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = logoUrl,
                onValueChange = { text ->
                    logoUrl = text
                    message = null
                },
                singleLine = true,
                placeholder = { Text("https://...", style = HintStyle) },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "Leave blank to show the first letter of the club name",
                style = HintStyle,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(24.dp))

            val shownMessage = message
            if (shownMessage != null) {
                Text(shownMessage, style = ErrorStyle, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
            }

            var saveText = "Save"
            if (saving) {
                saveText = "Saving..."
            }
            PillButton(
                text = saveText,
                enabled = !saving,
                onClick = {
                    val error = ClubRules.detailsError(description, logoUrl)
                    if (error != null) {
                        message = error
                    } else {
                        saving = true
                        ClubDetailsManager.updateDetails(club.id, description, logoUrl) { success, saveError ->
                            saving = false
                            if (success) {
                                onSaved()
                            } else if (saveError == null) {
                                message = "Could not save the club details"
                            } else {
                                message = saveError
                            }
                        }
                    }
                }
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
fun ClubEditPagePreview() {
    MyApplicationTheme {
        ClubEditPage(
            club = Club(
                id = "music",
                name = "Music Society",
                description = "Music Society is the home for music lovers at UNM."
            )
        )
    }
}
