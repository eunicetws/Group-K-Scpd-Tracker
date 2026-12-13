/*
 * Committee: change the club's image and description, laid out like Add Poster.
 * Used by mainApp when Edit is tapped on the club page.
 */
package com.example.myapplication.ui.club.committee

import com.example.myapplication.clubs.ClubManager
import com.example.myapplication.clubs.properties.Club
import com.example.myapplication.clubs.properties.ClubRules
import com.example.myapplication.ui.club.component.ClubLogo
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.R
import com.example.myapplication.events.EventMedia
import com.example.myapplication.ui.components.HeaderBack
import com.example.myapplication.ui.events.component.AddButton
import com.example.myapplication.ui.events.component.PillButton
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.White
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The page where the club's president changes its image and its description, laid out like Add Poster on
 * the create event page. The club name can not be changed here. Save checks the details, saves them and
 * then calls onSaved.
 *
 * @param club The club being edited.
 * @param modifier Modifier for the page's layout.
 * @param onBack Called when the back arrow is tapped.
 * @param onSaved Called after the details are saved.
 */
@Composable
fun ClubEditPage(
    club: Club,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onSaved: () -> Unit = {}
) {
    var description by remember { mutableStateOf(club.description) }
    // A picked image is kept as base64, older clubs may still have a web link
    var logo by remember { mutableStateOf(club.logoUrl) }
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
            Text(club.name, style = SectionTitleStyle, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))

            // The image as it will look, the first letter of the club name when there is none
            ClubLogo(club = club.copy(logoUrl = logo), size = 160)
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AddButton(
                    text = "Change Image",
                    icon = R.drawable.icon_document_edit,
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
                    val error = ClubRules.detailsError(description, logo)
                    if (error != null) {
                        message = error
                    } else {
                        saving = true
                        saveScope.launch {
                            try {
                                ClubManager.updateDetails(club.id, description, logo)
                                saving = false
                                onSaved()
                            } catch (e: Exception) {
                                saving = false
                                message = e.message ?: "Could not save the club details"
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

@Preview(name = "No description", showBackground = true, heightDp = 800)
@Composable
fun ClubEditPageEmptyPreview() {
    MyApplicationTheme {
        ClubEditPage(club = Club(id = "chess", name = "Chess Club"))
    }
}
