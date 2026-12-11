/*
 * Committee: the club's committee members and members.
 * Used by mainApp for the committee Members page.
 */
package com.example.myapplication.ui.club.committee
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.Filter
import com.example.myapplication.clubs.ClubMembers
import com.example.myapplication.clubs.MemberManager
import com.example.myapplication.clubs.MemberRules
import com.example.myapplication.clubs.MembershipRole
import com.example.myapplication.login.authentication.AuthManager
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
import kotlinx.coroutines.launch

/**
 * The Committee and Members page for a committee member. A bottom switch shows the committee or the
 * members, and a search box finds people by name or student ID. Only the president can change anything:
 * Add adds a committee member by student ID with their position, Remove takes a member out of the club until
 * the next 1 September, Edit changes a committee member's position or takes them off the committee, and
 * Pass Presidency hands the presidency to another committee member. Everyone else only sees the lists.
 *
 * @param people Everyone in the club, one row for each role they have.
 * @param modifier Modifier for the page's layout.
 * @param message Error to show under the search box, or null for none.
 * @param onAdd Called with the student ID, the position and what to call with the result.
 * @param onRemove Called with the member to remove and what to call with the result.
 * @param currentUid Id of the logged in user, used to check whether they are the president.
 * @param onEditPosition Called with the committee member, their new position and what to call with the result.
 * @param onRemoveFromCommittee Called with the committee member and what to call with the result.
 * @param onPassPresidency Called with the next president, the president's own new position and what to
 * call with the result.
 */
@Composable
fun ClubMembersPage(
    people: List<ClubMembers>,
    modifier: Modifier = Modifier,
    message: String? = null,
    onAdd: (String, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _ -> },
    onRemove: (ClubMembers, (Boolean, String?) -> Unit) -> Unit = { _, _ -> },
    currentUid: String? = null,
    onEditPosition: (ClubMembers, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _ -> },
    onRemoveFromCommittee: (ClubMembers, (Boolean, String?) -> Unit) -> Unit = { _, _ -> },
    onPassPresidency: (ClubMembers, String, (Boolean, String?) -> Unit) -> Unit = { _, _, _ -> }
) {
    var showCommittee by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var removing by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var addText by remember { mutableStateOf("") }
    var addPosition by remember { mutableStateOf("") }
    var addError by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var askToRemove by remember { mutableStateOf<ClubMembers?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<ClubMembers?>(null) }
    var editPosition by remember { mutableStateOf("") }
    var editError by remember { mutableStateOf<String?>(null) }
    // Ticked in the Edit popup to make the person being edited the next president
    var editPassRole by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var showPass by remember { mutableStateOf(false) }
    var passTo by remember { mutableStateOf<ClubMembers?>(null) }
    var passPosition by remember { mutableStateOf("") }
    var passError by remember { mutableStateOf<String?>(null) }

    // Only the president can change the members and positions
    val canManage = MemberRules.canManage(people, currentUid)

    val committee = MemberRules.ofRole(people, MembershipRole.COMMITTEE)
    val members = MemberRules.ofRole(people, MembershipRole.MEMBER)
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
                if (canManage && showCommittee) {
                    Spacer(Modifier.width(10.dp))
                    SmallPillButton(text = "Add", onClick = {
                        addText = ""
                        addPosition = ""
                        addError = null
                        showAdd = true
                    })
                } else if (canManage) {
                    Spacer(Modifier.width(10.dp))
                    var removeText = "Remove"
                    if (removing) {
                        removeText = "Done"
                    }
                    SmallPillButton(text = removeText, onClick = { removing = !removing })
                }
            }

            if (message != null) {
                Spacer(Modifier.height(8.dp))
                Text(message, style = ErrorStyle)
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
                    if (canManage) {
                        Text("", style = SmallTitleStyle, modifier = Modifier.weight(0.5f))
                    }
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
                                    MemberRules.positionText(person),
                                    style = BodyStyle,
                                    modifier = Modifier.weight(1f)
                                )
                                // The president edits everyone else, their own position changes when they pass it on
                                if (canManage) {
                                    if (person.uid == currentUid) {
                                        Text("", style = BodyStyle, modifier = Modifier.weight(0.5f))
                                    } else {
                                        Text(
                                            "Edit",
                                            style = BodyStyle.copy(color = Navy),
                                            modifier = Modifier
                                                .weight(0.5f)
                                                .clickable {
                                                    editing = person
                                                    editPosition = person.position
                                                    editPassRole = false
                                                    passPosition = ""
                                                    editError = null
                                                }
                                        )
                                    }
                                }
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
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = addPosition,
                        onValueChange = { text ->
                            addPosition = text
                            addError = null
                        },
                        singleLine = true,
                        label = { Text("Position") },
                        placeholder = { Text("For example Treasurer") }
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
                        onAdd(addText, addPosition) { success, error ->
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

    // Change a committee member's position, or take them off the committee
    val personToEdit = editing
    if (personToEdit != null) {
        AlertDialog(
            onDismissRequest = {
                if (!saving) {
                    editing = null
                }
            },
            title = { Text("Edit " + personToEdit.name) },
            text = {
                Column {
                    OutlinedTextField(
                        value = editPosition,
                        onValueChange = { text ->
                            editPosition = text
                            editError = null
                        },
                        // Locked on President while the role is being passed to them
                        enabled = !editPassRole,
                        singleLine = true,
                        label = { Text("Position") }
                    )
                    Spacer(Modifier.height(8.dp))

                    // Tick to hand the presidency to this person, Save then passes it on
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = editPassRole,
                            enabled = !saving,
                            onCheckedChange = { checked ->
                                editPassRole = checked
                                // Their position changes to President on its own, unticking puts it back
                                editPosition = if (checked) {
                                    MemberRules.PRESIDENT
                                } else {
                                    personToEdit.position
                                }
                                editError = null
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = LightBlue,
                                uncheckedColor = LightBlue,
                                checkmarkColor = Navy
                            )
                        )
                        Text("Pass President role", style = BodyStyle.copy(color = LightBlue))
                    }
                    if (editPassRole) {
                        OutlinedTextField(
                            value = passPosition,
                            onValueChange = { text ->
                                passPosition = text
                                editError = null
                            },
                            singleLine = true,
                            label = { Text("Your new position") }
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("You will no longer be able to change members and positions.", style = HintStyle)
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        enabled = !saving,
                        onClick = {
                            saving = true
                            onRemoveFromCommittee(personToEdit) { success, error ->
                                saving = false
                                if (success) {
                                    editing = null
                                } else if (error == null) {
                                    editError = "Could not take them off the committee"
                                } else {
                                    editError = error
                                }
                            }
                        }
                    ) { Text("Remove from committee", color = Red) }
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
                        if (editPassRole) {
                            // The president role goes to this person and the old president takes the new position
                            onPassPresidency(personToEdit, passPosition) { success, error ->
                                saving = false
                                if (success) {
                                    editing = null
                                } else if (error == null) {
                                    editError = "Could not pass the presidency on"
                                } else {
                                    editError = error
                                }
                            }
                        } else {
                            onEditPosition(personToEdit, editPosition) { success, error ->
                                saving = false
                                if (success) {
                                    editing = null
                                } else if (error == null) {
                                    editError = "Could not change the position"
                                } else {
                                    editError = error
                                }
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

    // The president picks the next president and their own new position
    if (showPass) {
        val others = mutableListOf<ClubMembers>()
        for (person in committee) {
            if (person.uid != currentUid) {
                others.add(person)
            }
        }
        AlertDialog(
            onDismissRequest = {
                if (!saving) {
                    showPass = false
                }
            },
            title = { Text("Pass Presidency") },
            text = {
                Column {
                    if (others.isEmpty()) {
                        Text("Add another committee member first.", style = HintStyle)
                    } else {
                        Text("Who will be the next president?", style = BodyStyle)
                        Spacer(Modifier.height(6.dp))
                        for (person in others) {
                            var rowColor = White
                            if (passTo?.uid == person.uid) {
                                rowColor = LightBlue
                            }
                            Text(
                                person.name + " (" + MemberRules.positionText(person) + ")",
                                style = BodyStyle,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowColor)
                                    .clickable {
                                        passTo = person
                                        passError = null
                                    }
                                    .padding(vertical = 8.dp, horizontal = 6.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = passPosition,
                            onValueChange = { text ->
                                passPosition = text
                                passError = null
                            },
                            singleLine = true,
                            label = { Text("Your new position") }
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("You will no longer be able to change members and positions.", style = HintStyle)
                    }
                    val shownPassError = passError
                    if (shownPassError != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(shownPassError, style = ErrorStyle)
                    }
                }
            },
            confirmButton = {
                var passText = "Pass"
                if (saving) {
                    passText = "Passing..."
                }
                TextButton(
                    enabled = !saving && others.isNotEmpty(),
                    onClick = {
                        val next = passTo
                        if (next == null) {
                            passError = "Pick the next president"
                        } else {
                            saving = true
                            onPassPresidency(next, passPosition) { success, error ->
                                saving = false
                                if (success) {
                                    showPass = false
                                } else if (error == null) {
                                    passError = "Could not pass the presidency on"
                                } else {
                                    passError = error
                                }
                            }
                        }
                    }
                ) { Text(passText) }
            },
            dismissButton = {
                TextButton(enabled = !saving, onClick = { showPass = false }) { Text("Cancel") }
            }
        )
    }

    // Ask before removing a member
    val personToRemove = askToRemove
    if (personToRemove != null) {
        AlertDialog(
            onDismissRequest = { askToRemove = null },
            title = { Text("Remove " + personToRemove.name + "?") },
            text = {
                val until = MemberRules.blockedUntil(System.currentTimeMillis())
                Text(
                    "They will no longer be a member of the club, and can not join again until " +
                        MemberRules.unblockDateText(until) + ".",
                    modifier = Modifier.fillMaxWidth(),
                    fontWeight = FontWeight.Bold,
                    color = Black
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    askToRemove = null
                    onRemove(personToRemove) { success, error ->
                        actionError = if (success) {
                            null
                        } else if (error == null) {
                            "Could not remove this member"
                        } else {
                            error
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
 * A small rounded button as tall as the search box beside it, for Add and Remove.
 *
 * @param text The button's text.
 * @param onClick Called when tapped.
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
 * Loads the club's people and saves Add, Remove, Edit and Pass Presidency to Firestore, then loads the
 * people again. Only the president's changes are sent.
 *
 * @param clubId The club the committee member is acting for, or null if none is picked.
 * @param modifier Modifier for the page's layout.
 */
@Composable
fun ClubMembersPageFirebase(clubId: String?, modifier: Modifier = Modifier) {
    val inPreviewPane = LocalInspectionMode.current
    var people by remember { mutableStateOf<List<ClubMembers>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refreshKey by remember { mutableIntStateOf(0) }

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
        try {
            people = MemberManager.loadMember(clubId)
            message = null
        } catch (e: Exception) {
            people = emptyList()
            message = e.message
        }
        loading = false
    }

    // Changes are saved in the background, so the page keeps responding
    val scope = rememberCoroutineScope()

    Box(modifier.fillMaxSize()) {
        val currentUid = AuthManager.currentUserId()
        // Saves one change, then loads the people again so the page shows what was saved.
        // done gets true and null, or false and the message to show.
        val save: (suspend () -> Unit, (Boolean, String?) -> Unit) -> Unit = { change, done ->
            scope.launch {
                try {
                    change()
                    refreshKey += 1
                    done(true, null)
                } catch (e: Exception) {
                    // Load again anyway, part of the change may already be saved
                    refreshKey += 1
                    done(false, e.message)
                }
            }
        }
        ClubMembersPage(
            people = people,
            message = message,
            currentUid = currentUid,
            onEditPosition = { person, position, done ->
                if (clubId == null) {
                    done(false, "No club selected")
                } else if (!MemberRules.canManage(people, currentUid)) {
                    done(false, "Only the president can change members and positions")
                } else {
                    save({ MemberManager.editPosition(clubId, person, position) }, done)
                }
            },
            onRemoveFromCommittee = { person, done ->
                if (clubId == null) {
                    done(false, "No club selected")
                } else if (!MemberRules.canManage(people, currentUid)) {
                    done(false, "Only the president can change members and positions")
                } else {
                    save({ MemberManager.removeFromCommittee(clubId, person) }, done)
                }
            },
            onPassPresidency = { next, position, done ->
                if (clubId == null || currentUid == null) {
                    done(false, "No club selected")
                } else {
                    save({ MemberManager.passPresidency(clubId, people, currentUid, next, position) }, done)
                }
            },
            onAdd = { studentId, position, done ->
                if (clubId == null) {
                    done(false, "No club selected")
                } else if (!MemberRules.canManage(people, currentUid)) {
                    done(false, "Only the president can change members and positions")
                } else {
                    save({ MemberManager.addByStudentId(clubId, studentId, MembershipRole.COMMITTEE, people, position) }, done)
                }
            },
            onRemove = { person, done ->
                if (clubId == null) {
                    done(false, "No club selected")
                } else if (!MemberRules.canManage(people, currentUid)) {
                    done(false, "Only the president can change members and positions")
                } else {
                    save({ MemberManager.removeMember(clubId, person.uid) }, done)
                }
            }
        )
        DelayedLoading(isLoading = loading)
    }
}

private fun samplePeople(): List<ClubMembers> {
    return listOf(
        ClubMembers("1", "Alex Tan", "20619586", MembershipRole.COMMITTEE, "President", isPresident = true),
        ClubMembers("2", "Bernice Song", "20595032", MembershipRole.COMMITTEE, "Treasurer"),
        ClubMembers("3", "Rebecca Pereira", "20619091", MembershipRole.COMMITTEE, "Secretary"),
        ClubMembers("4", "Lily Johnson", "20617074", MembershipRole.MEMBER),
        ClubMembers("5", "Mary Lin", "20617075", MembershipRole.MEMBER)
    )
}

// Alex Tan is the president, so Add, Edit and Pass Presidency show
@Preview(name = "Committee - president", showBackground = true, heightDp = 700)
@Composable
fun ClubMembersPagePreview() {
    MyApplicationTheme {
        ClubMembersPage(people = samplePeople(), currentUid = "1")
    }
}

// Bernice Song is on the committee but not president, so the lists can only be looked at
@Preview(name = "Committee - not president", showBackground = true, heightDp = 700)
@Composable
fun ClubMembersPageNotPresidentPreview() {
    MyApplicationTheme {
        ClubMembersPage(people = samplePeople(), currentUid = "2")
    }
}

@Preview(name = "Committee - no president yet", showBackground = true, heightDp = 700)
@Composable
fun ClubMembersPageNoPresidentPreview() {
    MyApplicationTheme {
        ClubMembersPage(
            people = listOf(
                ClubMembers("2", "Bernice Song", "20595032", MembershipRole.COMMITTEE, "Treasurer"),
                ClubMembers("4", "Lily Johnson", "20617074", MembershipRole.MEMBER)
            ),
            currentUid = "2"
        )
    }
}

@Preview(name = "Committee - empty", showBackground = true, heightDp = 700)
@Composable
fun ClubMembersPageEmptyPreview() {
    MyApplicationTheme {
        ClubMembersPage(people = emptyList())
    }
}
