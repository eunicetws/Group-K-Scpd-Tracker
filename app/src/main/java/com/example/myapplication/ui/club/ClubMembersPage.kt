package com.example.myapplication.ui.clubs

import com.example.myapplication.Filter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.memberships.ClubPeopleManager
import com.example.myapplication.memberships.ClubPeopleRules
import com.example.myapplication.memberships.ClubPerson
import com.example.myapplication.memberships.MembershipRole
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.components.Header
import com.example.myapplication.ui.components.SearchBar
import com.example.myapplication.ui.theme.Black
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.LightBlue
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.Red
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.White

/**
 * Params: people (everyone in the club), modifier, message (error to show), onAdd (student ID and what to
 * call with the result), onRemove (the member to remove, and what to call with the result)
 *
 * The Committee and Members page for a committee member. A bottom switch shows the committee or the
 * members, a search box finds people by name or student ID, Add adds a committee member by student ID,
 * and Remove takes a member out of the club.
 */
@Composable
fun ClubMembersPage(
    people: List<ClubPerson>,
    modifier: Modifier = Modifier,
    message: String? = null,
    onAdd: (String, (Boolean, String?) -> Unit) -> Unit = { _, _ -> },
    onRemove: (ClubPerson, (Boolean, String?) -> Unit) -> Unit = { _, _ -> }
) {
    var showCommittee by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var removing by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var addText by remember { mutableStateOf("") }
    var addError by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var askToRemove by remember { mutableStateOf<ClubPerson?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }

    val committee = ClubPeopleRules.ofRole(people, MembershipRole.COMMITTEE)
    val members = ClubPeopleRules.ofRole(people, MembershipRole.MEMBER)
    var shown = Filter.search(members, query) { person -> listOf(person.name, person.studentId) }
    var title = "Members"
    if (showCommittee) {
        shown = Filter.search(committee, query) { person -> listOf(person.name, person.studentId) }
        title = "Committee"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(White)
    ) {
        Header()

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Text(title, style = SectionTitleStyle, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))

            // Search, and Add for the committee or Remove for the members
            Row(verticalAlignment = Alignment.CenterVertically) {
                SearchBar(
                    query = query,
                    onQueryChange = { text -> query = text },
                    hint = "Search by Name or ID",
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                if (showCommittee) {
                    SmallPillButton(text = "Add", onClick = {
                        addText = ""
                        addError = null
                        showAdd = true
                    })
                } else {
                    var removeText = "Remove"
                    if (removing) {
                        removeText = "Done"
                    }
                    SmallPillButton(text = removeText, onClick = { removing = !removing })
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
                Text("Name", style = SmallTitleStyle, modifier = Modifier.weight(1.2f))
                Text("Student ID", style = SmallTitleStyle, modifier = Modifier.weight(1f))
                // Only the committee have a position, a member has none
                if (showCommittee) {
                    Text("Position", style = SmallTitleStyle, modifier = Modifier.weight(1f))
                } else if (removing) {
                    Text("", style = SmallTitleStyle, modifier = Modifier.weight(1f))
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), thickness = 2.dp, color = Navy)

            if (shown.isEmpty()) {
                Spacer(Modifier.height(12.dp))
                var emptyText = "No members yet"
                if (showCommittee) {
                    emptyText = "No committee yet"
                }
                if (query.trim().isNotEmpty()) {
                    emptyText = "No one matches your search"
                }
                Text(emptyText, style = HintStyle, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            } else {
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    items(shown, key = { person -> person.uid + "_" + person.role.name }) { person ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(person.name, style = BodyStyle, modifier = Modifier.weight(1.2f))
                            Text(person.studentId, style = BodyStyle, modifier = Modifier.weight(1f))
                            if (showCommittee) {
                                Text(
                                    ClubPeopleRules.positionText(person),
                                    style = BodyStyle,
                                    modifier = Modifier.weight(1f)
                                )
                            } else if (removing) {
                                Text(
                                    "Remove",
                                    style = BodyStyle.copy(color = Red),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { askToRemove = person }
                                )
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = LightBlue)
                    }
                }
            }
        }

        // The switch between the committee and the members
        HorizontalDivider(thickness = 2.dp, color = Navy)
        Row(modifier = Modifier.fillMaxWidth()) {
            SwitchOption(
                text = "Committee (" + committee.size + ")",
                isSelected = showCommittee,
                onClick = {
                    showCommittee = true
                    removing = false
                    actionError = null
                },
                modifier = Modifier.weight(1f)
            )
            SwitchOption(
                text = "Member (" + members.size + ")",
                isSelected = !showCommittee,
                onClick = {
                    showCommittee = false
                    actionError = null
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    // Add a committee member by student ID
    if (showAdd) {
        AlertDialog(
            onDismissRequest = {
                if (!adding) {
                    showAdd = false
                }
            },
            title = { Text("Add committee member") },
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

    // Ask before removing a member
    val personToRemove = askToRemove
    if (personToRemove != null) {
        AlertDialog(
            onDismissRequest = { askToRemove = null },
            title = { Text("Remove " + personToRemove.name + "?") },
            text = { Text("They will no longer be a member of the club.") },
            confirmButton = {
                TextButton(onClick = {
                    askToRemove = null
                    onRemove(personToRemove) { success, error ->
                        if (success) {
                            actionError = null
                        } else if (error == null) {
                            actionError = "Could not remove this member"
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
 * Params: text, onClick
 *
 * A small rounded button as tall as the search box beside it, for Add and Remove.
 */
@Composable
private fun SmallPillButton(text: String, onClick: () -> Unit) {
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
 * Params: clubId (the club the committee member is acting for), modifier
 *
 * Loads the club's people and saves Add and Remove to Firestore, then loads the people again.
 */
@Composable
fun ClubMembersPageFirebase(clubId: String?, modifier: Modifier = Modifier) {
    val inPreviewPane = LocalInspectionMode.current
    var people by remember { mutableStateOf<List<ClubPerson>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refreshKey by remember { mutableStateOf(0) }

    LaunchedEffect(clubId, refreshKey) {
        if (inPreviewPane) {
            loading = false
            return@LaunchedEffect
        }
        if (clubId == null) {
            message = "No club selected"
            loading = false
            return@LaunchedEffect
        }
        ClubPeopleManager.loadPeople(clubId) { loadedPeople, error ->
            people = loadedPeople
            message = error
            loading = false
        }
    }

    Box(modifier.fillMaxSize()) {
        ClubMembersPage(
            people = people,
            message = message,
            onAdd = { studentId, done ->
                if (clubId == null) {
                    done(false, "No club selected")
                } else {
                    ClubPeopleManager.addByStudentId(clubId, studentId, MembershipRole.COMMITTEE, people) { success, error ->
                        if (success) {
                            refreshKey = refreshKey + 1
                        }
                        done(success, error)
                    }
                }
            },
            onRemove = { person, done ->
                if (clubId == null) {
                    done(false, "No club selected")
                } else {
                    ClubPeopleManager.removeMember(clubId, person.uid) { success, error ->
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

private fun samplePeople(): List<ClubPerson> {
    return listOf(
        ClubPerson("1", "Alex Tan", "20619586", MembershipRole.COMMITTEE),
        ClubPerson("2", "Bernice Song", "20595032", MembershipRole.COMMITTEE),
        ClubPerson("3", "Rebecca Pereira", "20619091", MembershipRole.COMMITTEE),
        ClubPerson("4", "Lily Johnson", "20617074", MembershipRole.MEMBER),
        ClubPerson("5", "Mary Lin", "20617075", MembershipRole.MEMBER)
    )
}

@Preview(name = "Committee", showBackground = true, heightDp = 700)
@Composable
fun ClubMembersPagePreview() {
    MyApplicationTheme {
        ClubMembersPage(people = samplePeople())
    }
}

@Preview(name = "Committee - empty", showBackground = true, heightDp = 700)
@Composable
fun ClubMembersPageEmptyPreview() {
    MyApplicationTheme {
        ClubMembersPage(people = emptyList())
    }
}
