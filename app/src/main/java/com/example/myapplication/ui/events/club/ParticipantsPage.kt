/*
 * Committee: an approved event's sign-ups and participants.
 * Lets the committee add people by student ID, remove sign-ups and edit check in and check out times.
 * Used by ApprovedEventPages for the Sign-ups and participants tab.
 */
package com.example.myapplication.ui.events.club

import com.example.myapplication.Filter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.Format
import com.example.myapplication.events.properties.Event
import com.example.myapplication.events.ParticipantsManager
import com.example.myapplication.events.properties.SignUps
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.components.HeaderBack
import com.example.myapplication.ui.components.SearchBar
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.PageTitleStyle
import com.example.myapplication.ui.theme.Red
import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.White

/**
 * The Sign Ups and Participants pages of an approved event, with a switch at the bottom. Sign Ups lists
 * the people who signed up and has Remove. Participants lists the people who took part with when they
 * checked in and out, has Add for a student who did not sign up, and Edit to change the times.
 *
 * @param eventTitle The event's title, shown at the top.
 * @param people Everyone who signed up for the event.
 * @param modifier Layout changes from the caller.
 * @param message Error to show.
 * @param onBack Called when Back is tapped.
 * @param onRemove Called with the person to take off the sign-ups, and what to call with the result.
 * @param onAdd Called with a student ID to add as a participant, and what to call with the result.
 * @param onSaveTimes Called with the participant, the typed check in and check out, and what to call with the result.
 */
@Composable
fun ParticipantsPage(
    eventTitle: String,
    people: List<SignUps>,
    modifier: Modifier = Modifier,
    message: String? = null,
    onBack: () -> Unit = {},
    onRemove: (SignUps, (Boolean, String?) -> Unit) -> Unit = { _, _ -> },
    onAdd: (String, (Boolean, String?) -> Unit) -> Unit = { _, _ -> },
    onSaveTimes: (SignUps, String, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _, _ -> }
) {
    var showSignUps by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var removing by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var addText by remember { mutableStateOf("") }
    var addError by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var askToRemove by remember { mutableStateOf<SignUps?>(null) }
    var editing by remember { mutableStateOf<SignUps?>(null) }
    var checkInText by remember { mutableStateOf("") }
    var checkOutText by remember { mutableStateOf("") }
    // Which of the two times the open popup changes
    var editingSignIn by remember { mutableStateOf(true) }
    var editError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }

    val participants = ParticipantsManager.participants(people)
    // Everyone who signed in is listed, so a missing sign out can be added. Only those with both are counted
    var shown = Filter.search(ParticipantsManager.signedIn(people), query) { person -> listOf(person.name, person.studentId) }
    if (showSignUps) {
        shown = Filter.search(people, query) { person -> listOf(person.name, person.studentId) }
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
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Text(eventTitle, style = PageTitleStyle, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), thickness = 2.dp, color = LightBlue)

            // Search, and Remove for the sign-ups or Add for the participants
            Row(verticalAlignment = Alignment.CenterVertically) {
                SearchBar(
                    query = query,
                    onQueryChange = { text -> query = text },
                    hint = "Search by Name or ID",
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                if (showSignUps) {
                    var removeText = "Remove"
                    if (removing) {
                        removeText = "Done"
                    }
                    SmallButton(text = removeText, onClick = { removing = !removing })
                } else {
                    SmallButton(text = "Add", onClick = {
                        addText = ""
                        addError = null
                        showAdd = true
                    })
                }
            }

            val shownMessage = message
            if (shownMessage != null) {
                Spacer(Modifier.height(8.dp))
                Text(shownMessage, style = ErrorStyle)
            }
            val shownActionError = actionError
            if (shownActionError != null) {
                Spacer(Modifier.height(8.dp))
                Text(shownActionError, style = ErrorStyle)
            }

            Spacer(Modifier.height(12.dp))

            // The table
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Name", style = SmallTitleStyle, modifier = Modifier.weight(1.3f))
                Text("Student ID", style = SmallTitleStyle, modifier = Modifier.weight(1.1f))
                if (showSignUps && removing) {
                    Spacer(Modifier.width(64.dp))
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), thickness = 2.dp, color = Navy)

            if (shown.isEmpty()) {
                Spacer(Modifier.height(12.dp))
                var emptyText = "No participants yet"
                if (showSignUps) {
                    emptyText = "No sign ups yet"
                }
                if (query.trim().isNotEmpty()) {
                    emptyText = "No one matches your search"
                }
                Text(emptyText, style = HintStyle, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            } else {
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    items(shown, key = { person -> person.uid }) { person ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(person.name, style = BodyStyle, modifier = Modifier.weight(1.3f))
                                Text(person.studentId, style = BodyStyle, modifier = Modifier.weight(1.1f))
                                if (showSignUps && removing) {
                                    Text(
                                        "Remove",
                                        style = BodyStyle.copy(color = Red),
                                        modifier = Modifier
                                            .width(64.dp)
                                            .clickable { askToRemove = person }
                                    )
                                }
                            }
                            if (!showSignUps) {
                                val edit: (Boolean) -> Unit = { signIn ->
                                    editing = person
                                    editingSignIn = signIn
                                    checkInText = Format.formatForInput(person.checkIn)
                                    checkOutText = Format.formatForInput(person.checkOut)
                                    editError = null
                                }
                                TimeLine("Sign in", person.checkIn, onEdit = { edit(true) })
                                TimeLine("Sign out", person.checkOut, onEdit = { edit(false) })
                                if (!person.isComplete) {
                                    Text("Not counted ", style = ErrorStyle)
                                }
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = LightBlue)
                    }
                }
            }
        }

        // The switch between the sign-ups and the participants
        HorizontalDivider(thickness = 2.dp, color = Navy)
        Row(modifier = Modifier.fillMaxWidth()) {
            SwitchOption(
                text = "Sign Ups (" + people.size + ")",
                isSelected = showSignUps,
                onClick = {
                    showSignUps = true
                    actionError = null
                },
                modifier = Modifier.weight(1f)
            )
            SwitchOption(
                text = "Participants (" + participants.size + ")",
                isSelected = !showSignUps,
                onClick = {
                    showSignUps = false
                    removing = false
                    actionError = null
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    // Add a participant by student ID
    if (showAdd) {
        AlertDialog(
            onDismissRequest = {
                if (!adding) {
                    showAdd = false
                }
            },
            title = { Text("Add participant") },
            text = {
                Column {
                    OutlinedTextField(
                        value = addText,
                        onValueChange = { text ->
                            addText = text
                            addError = null
                        },
                        singleLine = true,
                        label = { Text("Student ID") }
                    )
                    Text("They are signed in now, and count once signed out", style = HintStyle)
                    val shownAddError = addError
                    if (shownAddError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(shownAddError, style = ErrorStyle)
                    }
                }
            },
            confirmButton = {
                var addButtonText = "Add"
                if (adding) {
                    addButtonText = "Adding..."
                }
                TextButton(
                    enabled = !adding,
                    onClick = {
                        adding = true
                        onAdd(addText) { success, error ->
                            adding = false
                            if (success) {
                                showAdd = false
                            } else if (error == null) {
                                addError = "Could not add this student"
                            } else {
                                addError = error
                            }
                        }
                    }
                ) { Text(addButtonText) }
            },
            dismissButton = {
                TextButton(enabled = !adding, onClick = { showAdd = false }) { Text("Cancel") }
            }
        )
    }

    // Change when a participant checked in and out
    val personToEdit = editing
    if (personToEdit != null) {
        AlertDialog(
            onDismissRequest = {
                if (!saving) {
                    editing = null
                }
            },
            title = { Text(personToEdit.name) },
            text = {
                Column {
                    // Only the time whose Edit was tapped, the other one stays as it is
                    OutlinedTextField(
                        value = if (editingSignIn) checkInText else checkOutText,
                        onValueChange = { text ->
                            if (editingSignIn) {
                                checkInText = text
                            } else {
                                checkOutText = text
                            }
                            editError = null
                        },
                        singleLine = true,
                        label = { Text(if (editingSignIn) "Sign in" else "Sign out") },
                        placeholder = { Text("2026-10-24 10:30") }
                    )
                    val shownEditError = editError
                    if (shownEditError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(shownEditError, style = ErrorStyle)
                    }
                }
            },
            confirmButton = {
                var saveText = "Save"
                if (saving) {
                    saveText = "Saving..."
                }
                TextButton(
                    enabled = !saving,
                    onClick = {
                        saving = true
                        onSaveTimes(personToEdit, checkInText, checkOutText) { success, error ->
                            saving = false
                            if (success) {
                                editing = null
                            } else if (error == null) {
                                editError = "Could not save the times"
                            } else {
                                editError = error
                            }
                        }
                    }
                ) { Text(saveText) }
            },
            dismissButton = {
                TextButton(enabled = !saving, onClick = { editing = null }) { Text("Cancel") }
            }
        )
    }

    // Ask before taking someone off the sign-ups
    val personToRemove = askToRemove
    if (personToRemove != null) {
        AlertDialog(
            onDismissRequest = { askToRemove = null },
            title = { Text("Remove " + personToRemove.name + "?") },
            text = { Text("They will no longer be signed up for this event.") },
            confirmButton = {
                TextButton(onClick = {
                    askToRemove = null
                    onRemove(personToRemove) { success, error ->
                        if (success) {
                            actionError = null
                        } else if (error == null) {
                            actionError = "Could not remove this person"
                        } else {
                            actionError = error
                        }
                    }
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { askToRemove = null }) { Text("Keep") }
            }
        )
    }
}

/**
 * One of a participant's two times, with its Edit beside it.
 *
 * @param label "Sign in" or "Sign out".
 * @param millis The time, or null if there is none.
 * @param onEdit Called when Edit is tapped.
 */
@Composable
private fun TimeLine(label: String, millis: Long?, onEdit: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label + ": " + Format.formatTime(millis), style = HintStyle, modifier = Modifier.weight(1f))
        Text(
            "Edit",
            style = BodyStyle.copy(color = Navy),
            modifier = Modifier
                .clickable { onEdit() }
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

// A small rounded button as tall as the search box beside it
@Composable
private fun SmallButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = LightBlue, contentColor = Black),
        elevation = null,
        border = BorderStroke(1.dp, Navy),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        modifier = Modifier.height(36.dp)
    ) {
        Text(text, style = SmallTitleStyle)
    }
}

// One side of the Sign Ups / Participants switch, light blue when it is the one showing
@Composable
private fun SwitchOption(text: String, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    var background = White
    if (isSelected) {
        background = LightBlue
    }
    Box(
        modifier = modifier
            .background(background)
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = SmallTitleStyle)
    }
}

/**
 * Loads the event's sign-ups and saves Remove, Add and Edit to Firestore, then loads the people again.
 *
 * @param event The event shown.
 * @param clubId The club that holds the event.
 * @param modifier Layout changes from the caller.
 * @param onBack Called when Back is tapped.
 */
@Composable
fun EventPeoplePageFirebase(event: Event, clubId: String?, modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val inPreviewPane = LocalInspectionMode.current
    var people by remember { mutableStateOf<List<SignUps>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refreshKey by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(event.id, refreshKey) {
        if (inPreviewPane) {
            loading = false
            return@LaunchedEffect
        }
        try {
            people = ParticipantsManager.loadParticipants(event.id, event.clubId)
            message = null
        } catch (e: Exception) {
            print("Error: $e")
            message = e.message
        }
        loading = false
    }

    Box(modifier.fillMaxSize()) {
        ParticipantsPage(
            eventTitle = event.title,
            people = people,
            message = message,
            onBack = onBack,
            onRemove = { person, done ->
                ParticipantsManager.removeSignUp(event.id, person.uid) { success, error ->
                    if (success) {
                        refreshKey = refreshKey + 1
                    }
                    done(success, error)
                }
            },
            onAdd = { studentId, done ->
                scope.launch {
                    try {
                        ParticipantsManager.addParticipantByStudentId(event.id, studentId, people, System.currentTimeMillis())
                        refreshKey = refreshKey + 1
                        done(true, null)
                    } catch (e: Exception) {
                        print("Error: $e")
                        done(false, e.message)
                    }
                }
            },
            onSaveTimes = { person, checkInText, checkOutText, done ->
                val times = ParticipantsManager.readTimes(checkInText, checkOutText)
                val timesError = times.third
                if (timesError != null) {
                    done(false, timesError)
                } else {
                    ParticipantsManager.saveAttendance(event.id, person.uid, times.first, times.second) { success, error ->
                        if (success) {
                            refreshKey = refreshKey + 1
                        }
                        done(success, error)
                    }
                }
            }
        )
        DelayedLoading(isLoading = loading)
    }
}

// Sample sign-ups, some who attended and some who did not, for the preview
private fun samplePeople(): List<SignUps> {
    val now = System.currentTimeMillis()
    return listOf(
        SignUps("1", "Jason Todd", "20119033", "Computer Science", false, true, now - 3_600_000L, null),
        SignUps("2", "Terry Olsen", "20119033", "Mathematics", true, true, now - 3_000_000L, now - 600_000L),
        SignUps("3", "Henrik Ingas", "20119033", "Computer Science", false, false, null, null)
    )
}

@Preview(name = "Event people", showBackground = true, heightDp = 700)
@Composable
fun ParticipantsPagePreview() {
    MyApplicationTheme {
        ParticipantsPage(eventTitle = "Music Festival", people = samplePeople())
    }
}
