/*
 * Admin: add a new club with its image, name, category, description and president, laid out like the committee's
 * club edit page. Used by the admin Clubs tab in mainApp.
 */
package com.example.myapplication.ui.club.admin

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.clubs.AdminClubManager
import com.example.myapplication.clubs.properties.Club
import com.example.myapplication.clubs.properties.ClubRules
import com.example.myapplication.events.EventMedia
import com.example.myapplication.ui.club.component.ClubLogo
import com.example.myapplication.ui.components.Dropdown
import com.example.myapplication.ui.components.HeaderBack
import com.example.myapplication.ui.events.component.CLUB_CATEGORIES
import com.example.myapplication.ui.events.component.AddButton
import com.example.myapplication.ui.events.component.PillButton
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.White
import com.example.myapplication.ui.theme.boxColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The page where the admin adds a club. The image is picked from the phone and made smaller the same way as event
 * posters. The president's student ID is required, and they become the club's first committee member and president.
 * Add checks the details, saves the club and then calls onAdded.
 *
 * @param modifier Modifier for the page's layout.
 * @param onBack Called when the back arrow is tapped.
 * @param onAdded Called with the new club's id after it is saved.
 */
@Composable
fun AddClubPage(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onAdded: (String) -> Unit = {}
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var presidentId by remember { mutableStateOf("") }
    // A picked image is kept as base64
    var logo by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    // Saving runs in the background, so the page keeps responding
    val saveScope = rememberCoroutineScope()

    // Pick an image from the phone, made smaller and turned into base64 the same way as posters
    var pickImage: () -> Unit = {}
    val inPreviewPane = LocalInspectionMode.current
    if (!inPreviewPane) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    val result = withContext(Dispatchers.Default) { EventMedia.posterFromUri(context, uri) }
                    val image = result.poster
                    val error = result.error
                    if (image != null) {
                        logo = image.image
                        message = null
                    } else if (error != null) {
                        message = error
                    } else {
                        message = "Could not use this image, try another one"
                    }
                }
            }
        }
        pickImage = {
            imageLauncher.launch(arrayOf("image/*"))
        }
    }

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
            Text("Add Club", style = SectionTitleStyle, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))

            // The image as it will look, the first letter of the club name when there is none
            ClubLogo(club = Club(name = name, logoUrl = logo), size = 160)
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AddButton(
                    text = if (logo.isEmpty()) "Add Image" else "Change Image",
                    icon = R.drawable.icon_document_add,
                    onClick = pickImage,
                    enabled = !saving
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Image only, ${EventMedia.MAXIMUM_POSTER_KB} KB at most",
                style = HintStyle,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))

            FieldLabel("Club name")
            OutlinedTextField(
                value = name,
                onValueChange = { text ->
                    name = text
                    message = null
                },
                singleLine = true,
                colors = boxColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))
            FieldLabel("Category")
            // The same categories as the clubs list filter, so every new club can be found by it
            Dropdown(
                selected = category.ifEmpty { "Choose a category" },
                options = CLUB_CATEGORIES,
                onSelect = { index ->
                    category = CLUB_CATEGORIES[index]
                    message = null
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))
            FieldLabel("Description")
            OutlinedTextField(
                value = description,
                onValueChange = { text ->
                    description = text
                    message = null
                },
                minLines = 5,
                colors = boxColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                description.trim().length.toString() + " / " + ClubRules.MAX_DESCRIPTION_LENGTH,
                style = HintStyle,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))
            FieldLabel("President's student ID")
            OutlinedTextField(
                value = presidentId,
                onValueChange = { text ->
                    presidentId = text
                    message = null
                },
                singleLine = true,
                colors = boxColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "They become the club's first committee member, with the position President.",
                style = HintStyle,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(24.dp))

            val shownMessage = message
            if (shownMessage != null) {
                Text(shownMessage, style = ErrorStyle, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
            }

            PillButton(
                text = if (saving) "Adding..." else "Add Club",
                enabled = !saving,
                onClick = {
                    val error = ClubRules.newClubError(name, description, logo)
                    if (error != null) {
                        message = error
                    } else if (category.isBlank()) {
                        message = "Choose a category"
                    } else if (presidentId.isBlank()) {
                        message = "Enter the president's student ID"
                    } else {
                        saving = true
                        saveScope.launch {
                            try {
                                val clubId = AdminClubManager.createClub(name, description, logo, category, presidentId)
                                saving = false
                                onAdded(clubId)
                            } catch (e: Exception) {
                                saving = false
                                message = e.message ?: "Could not add the club"
                            }
                        }
                    }
                }
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * The label above a box on the Add Club page.
 *
 * @param text The label.
 */
@Composable
private fun FieldLabel(text: String) {
    Text(text, style = BodyStyle, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp))
}

@Preview(showBackground = true, heightDp = 1000)
@Composable
fun AddClubPagePreview() {
    MyApplicationTheme {
        AddClubPage()
    }
}
