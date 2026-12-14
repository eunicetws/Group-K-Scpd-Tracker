package com.example.myapplication.ui.courses.admin

import com.example.myapplication.Filter
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.courses.SchoolManager
import com.example.myapplication.courses.School
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.boxColors
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.SectionTitleStyle
import kotlinx.coroutines.launch

/**
 * Admin page for adding a school and listing the existing schools.
 *
 * Before adding, all schools are loaded to check that the school code is not already used.
 * The new list is then saved and the page reloads.
 *
 * @param modifier Modifier applied to the page.
 * @return Nothing. This function draws the page.
 */
@Composable
fun AddSchool(modifier: Modifier = Modifier) {
    var schools by remember { mutableStateOf<List<School>>(emptyList()) }
    var message by remember { mutableStateOf("") }

    var activeFilter by rememberSaveable { mutableStateOf(true) }   // start on active schools

    val scope = rememberCoroutineScope()

    /**
     * Loads the schools into the list shown on the page, using the current active filter.
     *
     * Runs in a coroutine.
     * The schools are sorted by school code from A to Z.
     */
    fun load() {
        scope.launch {
            try {
                val list = SchoolManager.getSchools(activeFilter = activeFilter)
                schools = Filter.sortByText(list, true) { school -> school.schoolID } // A to Z
            } catch (e: Exception) {
                message = "Could not load schools: " + e.message
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    var schoolCode by remember { mutableStateOf("") }
    var schoolName by remember { mutableStateOf("") }

    // The admin app's header and footer already leave room for the phone's bars
    Scaffold(modifier = modifier.fillMaxSize(), contentWindowInsets = WindowInsets(0, 0, 0, 0)) { innerPadding ->

        // Add School
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Add School",
                    style = SectionTitleStyle,
                    color = Navy
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = schoolCode,
                        onValueChange = { newCode -> schoolCode = newCode.uppercase() }, // all caps
                        label = { Text("Code") },
                        colors = boxColors(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = schoolName,
                        onValueChange = { text -> schoolName = text },
                        label = { Text("School name") },
                        colors = boxColors(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), // last box
                        modifier = Modifier.weight(2f)
                    )
                }
                Button(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),   // stick to the right
                    onClick = {
                    if (schoolCode.isBlank() || schoolName.isBlank()) {
                        message = "Enter a school code and name"
                    } else {
                        scope.launch {
                            // load ALL schools
                            var allSchools = emptyList<School>()
                            try {
                                allSchools = SchoolManager.getSchools(activeFilter = null)
                            } catch (e: Exception) {
                                message = "Could not load schools: " + e.message
                                return@launch
                            }

                            // check school exists
                            var exists = false
                            for ((schoolID) in allSchools) {
                                if (schoolID == schoolCode.trim()) {
                                    exists = true
                                    message =
                                        "School code " + schoolCode.trim() + " already exists"
                                }
                            }

                            // Add new
                            if (!exists) {
                                val new = mutableListOf<School>()
                                new.addAll(allSchools)
                                new.add(School(schoolCode.trim(), schoolName.trim()))

                                // write to Firestore, then reload once the save is done
                                try {
                                    SchoolManager.saveSchools(new)
                                    message = ""
                                    schoolCode = ""
                                    schoolName = ""
                                    load()
                                } catch (e: Exception) {
                                    message = "Could not save school: " + e.message
                                }
                            }
                        }
                    }
                }) {
                    Text("Add School")
                }
            }

           HorizontalDivider()

            Text(
                text = "Existing Schools",
                style = SectionTitleStyle,
                color = Navy
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Show active only", modifier = Modifier.weight(1f))
                Switch(
                    checked = activeFilter,
                    onCheckedChange = { on ->
                        activeFilter = on
                        load()
                    }
                )
            }

            if (schools.isEmpty()) {
                Text("No schools")
            }

            for ((schoolID, schoolName1, _, active) in schools) {
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp)   // space inside the card
                    ) {
                        Text(
                            text = schoolID,
                            style = MaterialTheme.typography.titleMedium,
                            color = Navy
                    )

                        Text(
                            text = schoolName1,
                            style = MaterialTheme.typography.bodyMedium
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = if (active) "Active" else "Inactive",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active)
                            Navy
                        else
                            MaterialTheme.colorScheme.error
                    )
                    }
                }
            }

            if (message.isNotEmpty()) {
                Text(message)
            }
        }
    }

}

/**
 * Android Studio preview of the school page.
 *
 * @return Nothing. This function draws the preview.
 */
@Preview(showSystemUi = true)
@Composable
fun AddSchoolPreview() {
    MyApplicationTheme {
        AddSchool()
    }
}
