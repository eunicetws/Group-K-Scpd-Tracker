/*
 * Admin: the committee and members of one club, shown at the bottom of the admin's club page. The admin can add and
 * remove committee members, remove members, and choose the club's president. Students join a club themselves, so
 * the admin does not add members. Used by the admin Clubs tab in mainApp.
 */
package com.example.myapplication.ui.club.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.clubs.AdminClubManager
import com.example.myapplication.clubs.ClubMembers
import com.example.myapplication.clubs.MemberManager
import com.example.myapplication.clubs.MemberRules
import com.example.myapplication.clubs.MembershipRole
import com.example.myapplication.ui.events.component.PillButton
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.ErrorStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.SectionTitleStyle
import com.example.myapplication.ui.theme.boxColors
import kotlinx.coroutines.launch

/**
 * What the admin can do on a club's committee and members. Each action is called with a function to call back
 * with null when it worked, or the message to show when it did not.
 *
 * @property addCommittee Adds a committee member: student ID, position, is president, and the old president's
 * new position or null to take them off the committee.
 * @property makePresident Makes a committee member president, with the old president's new position or null.
 * @property removeCommittee Takes someone off the committee.
 * @property removeMember Takes a member out of the club.
 */
class CommitteeActions(
    val addCommittee: (String, String, Boolean, String?, (String?) -> Unit) -> Unit,
    val makePresident: (ClubMembers, String?, (String?) -> Unit) -> Unit,
    val removeCommittee: (ClubMembers, (String?) -> Unit) -> Unit,
    val removeMember: (ClubMembers, (String?) -> Unit) -> Unit
)

/**
 * The club's committee and members that load themselves, with the admin's actions. Everything loads again after
 * a change.
 *
 * @param clubId Id of the club.
 */
@Composable
fun AdminClubCommittee(clubId: String) {
    var people by remember(clubId) { mutableStateOf<List<ClubMembers>>(emptyList()) }
    var loadError by remember(clubId) { mutableStateOf<String?>(null) }
    var reload by remember(clubId) { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val inPreviewPane = LocalInspectionMode.current

    LaunchedEffect(clubId, reload) {
        if (inPreviewPane) {
            return@LaunchedEffect
        }
        try {
            people = MemberManager.loadMember(clubId)
            loadError = null
        } catch (e: Exception) {
            loadError = "Could not load the committee and members: " + e.message
        }
    }

    // Runs one action in the background, then loads everything again if it worked
    fun run(action: suspend () -> Unit, done: (String?) -> Unit) {
        scope.launch {
            try {
                action()
                reload++
                done(null)
            } catch (e: Exception) {
                done(e.message ?: "Something went wrong, please try again")
            }
        }
    }

    AdminClubCommitteeContent(
        people = people,
        loadError = loadError,
        actions = CommitteeActions(
            addCommittee = { studentId, position, isPresident, oldPosition, done ->
                run({ AdminClubManager.addCommittee(clubId, studentId, position, isPresident, oldPosition, people) }, done)
            },
            makePresident = { person, oldPosition, done ->
                run({ AdminClubManager.switchPresident(clubId, people, person, oldPosition) }, done)
            },
            removeCommittee = { person, done ->
                run({ AdminClubManager.removeCommittee(clubId, person) }, done)
            },
            removeMember = { person, done ->
                run({ AdminClubManager.removeMember(clubId, person) }, done)
            }
        )
    )
}

/**
 * The committee and members with the admin's actions, with no Firebase.
 *
 * The president is listed first and can not be removed: another committee member has to be made president first.
 * Whenever someone else becomes president, the admin chooses whether the old president stays on the committee
 * with a new position or is taken off it, so the club always has exactly one president.
 *
 * @param people Everyone in the club, one row for each role.
 * @param loadError Why the club's people could not be loaded, or null.
 * @param actions What happens when the admin adds, removes or changes someone.
 */
@Composable
fun AdminClubCommitteeContent(people: List<ClubMembers>, loadError: String?, actions: CommitteeActions) {
    val committee = MemberRules.ofRole(people, MembershipRole.COMMITTEE)
        .sortedByDescending { person -> MemberRules.isPresident(person) }
    val president = MemberRules.presidentOf(people)

    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    // The person waiting for the admin to confirm making them president or removing them
    var makingPresident by remember { mutableStateOf<ClubMembers?>(null) }
    var removing by remember { mutableStateOf<ClubMembers?>(null) }

    // Shows the result of an action, and tells the caller whether it worked
    fun finished(success: String, onSuccess: () -> Unit = {}): (String?) -> Unit = { error ->
        busy = false
        if (error == null) {
            message = success
            messageIsError = false
            onSuccess()
        } else {
            message = error
            messageIsError = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (loadError != null) {
            Text(loadError, style = ErrorStyle)
        }
        val shown = message
        if (shown != null) {
            Text(shown, style = if (messageIsError) ErrorStyle else BodyStyle)
        }

        // Committee
        Text("Committee", style = SectionTitleStyle)
        if (committee.isEmpty()) {
            Text("No committee members yet", style = HintStyle)
        }
        for (person in committee) {
            PersonCard(person = person) {
                if (!MemberRules.isPresident(person)) {
                    Row {
                        TextButton(onClick = { makingPresident = person }, enabled = !busy) {
                            Text("Make President")
                        }
                        TextButton(onClick = { removing = person }, enabled = !busy) {
                            Text("Remove")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        AddCommitteeForm(president = president, busy = busy, onAdd = { studentId, position, isPresident, oldPosition, done ->
            busy = true
            actions.addCommittee(studentId, position, isPresident, oldPosition) { error ->
                finished(if (isPresident) "Added as president" else "Added to the committee")(error)
                done(error)
            }
        })
    }

    // Make President: choose what happens to the old president, if there is one
    val newPresident = makingPresident
    if (newPresident != null) {
        MakePresidentDialog(
            person = newPresident,
            oldPresident = president,
            onCancel = { makingPresident = null },
            onConfirm = { oldPosition ->
                makingPresident = null
                busy = true
                actions.makePresident(newPresident, oldPosition, finished(newPresident.name + " is now the president"))
            }
        )
    }

    // Remove: confirm first, it can not be undone from here
    val leaving = removing
    if (leaving != null) {
        val fromCommittee = leaving.role == MembershipRole.COMMITTEE
        val what = if (fromCommittee) "off the committee" else "out of the club"
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove " + leaving.name + "?") },
            text = { Text("This takes " + leaving.name + " " + what + ".") },
            confirmButton = {
                TextButton(onClick = {
                    removing = null
                    busy = true
                    if (fromCommittee) {
                        actions.removeCommittee(leaving, finished(leaving.name + " was taken off the committee"))
                    } else {
                        actions.removeMember(leaving, finished(leaving.name + " was removed from the club"))
                    }
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) { Text("Cancel") }
            }
        )
    }
}

/**
 * One person in the club: their name, student ID and position, with the admin's buttons below.
 *
 * @param person The person.
 * @param actions The buttons or note shown below their details.
 */
@Composable
private fun PersonCard(person: ClubMembers, actions: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(person.name, style = BodyStyle, color = Navy)
            Text("Student ID: " + person.studentId, style = HintStyle)
            if (person.role == MembershipRole.COMMITTEE) {
                var position = MemberRules.positionText(person)
                if (MemberRules.isPresident(person)) {
                    position = MemberRules.PRESIDENT
                }
                Text(position, style = BodyStyle)
            }
            actions()
        }
    }
}

/**
 * The Add Committee form. Ticking Is President fills the position with President, and when the club already has
 * a president, asks what happens to them.
 *
 * @param president The club's president now, or null if there is none.
 * @param busy True while another change is saving.
 * @param onAdd Called with the student ID, the position, whether they are president, the old president's new
 * position or null, and a function to call with null when they were added, which empties the form.
 */
@Composable
private fun AddCommitteeForm(
    president: ClubMembers?,
    busy: Boolean,
    onAdd: (String, String, Boolean, String?, (String?) -> Unit) -> Unit
) {
    var studentId by remember { mutableStateOf("") }
    var position by remember { mutableStateOf("") }
    var isPresident by remember { mutableStateOf(false) }
    var keepOld by remember { mutableStateOf(true) }
    // The admin types the old president's new position
    var oldPosition by remember { mutableStateOf("") }

    Text("Add Committee", style = SectionTitleStyle)
    StudentIdBox(studentId) { text -> studentId = text }

    // A president's position is always President, so the box is filled and locked
    OutlinedTextField(
        value = if (isPresident) MemberRules.PRESIDENT else position,
        onValueChange = { text -> position = text },
        label = { Text("Position, for example Treasurer") },
        singleLine = true,
        enabled = !isPresident,
        colors = boxColors(),
        modifier = Modifier.fillMaxWidth()
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = isPresident, onCheckedChange = { checked -> isPresident = checked })
        Text("Is President", style = BodyStyle)
    }
    if (isPresident && president != null) {
        OldPresidentChoice(
            oldPresident = president,
            keep = keepOld,
            onKeepChange = { keep -> keepOld = keep },
            position = oldPosition,
            onPositionChange = { text -> oldPosition = text }
        )
    }

    PillButton(
        text = if (busy) "Saving..." else "Add Committee",
        enabled = !busy,
        onClick = {
            val old = if (keepOld) oldPosition else null
            onAdd(studentId, position, isPresident, old) { error ->
                if (error == null) {
                    studentId = ""
                    position = ""
                    isPresident = false
                    keepOld = true
                    oldPosition = ""
                }
            }
        }
    )
}

/**
 * A box for a student ID, with the number keyboard.
 *
 * @param value What is typed.
 * @param onValueChange Called as it is typed.
 */
@Composable
private fun StudentIdBox(value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text("Student ID") },
        singleLine = true,
        colors = boxColors(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * Asks what happens to the old president when someone else becomes president: stay on the committee with a new
 * position, or be taken off the committee.
 *
 * @param oldPresident The president now.
 * @param keep True if they stay on the committee.
 * @param onKeepChange Called when a choice is picked.
 * @param position Their new position if they stay.
 * @param onPositionChange Called as the position is typed.
 */
@Composable
private fun OldPresidentChoice(
    oldPresident: ClubMembers,
    keep: Boolean,
    onKeepChange: (Boolean) -> Unit,
    position: String,
    onPositionChange: (String) -> Unit
) {
    Column {
        Text("A club has one president. What happens to " + oldPresident.name + "?", style = BodyStyle)
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = keep, onClick = { onKeepChange(true) })
            Text("Stay on the committee as:", style = BodyStyle)
        }
        if (keep) {
            OutlinedTextField(
                value = position,
                onValueChange = onPositionChange,
                label = { Text("Their new position") },
                placeholder = { Text("For example Vice President", style = HintStyle) },
                singleLine = true,
                colors = boxColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = !keep, onClick = { onKeepChange(false) })
            Text("Take them off the committee", style = BodyStyle)
        }
    }
}

/**
 * Confirms making a committee member president. If the club already has a president, it asks what happens to them.
 *
 * @param person The committee member who becomes president.
 * @param oldPresident The president now, or null if there is none.
 * @param onCancel Called when Cancel is tapped.
 * @param onConfirm Called with the old president's new position, or null to take them off the committee.
 */
@Composable
private fun MakePresidentDialog(
    person: ClubMembers,
    oldPresident: ClubMembers?,
    onCancel: () -> Unit,
    onConfirm: (String?) -> Unit
) {
    var keep by remember { mutableStateOf(true) }
    // The admin types the old president's new position
    var position by remember { mutableStateOf("") }
    val error = if (oldPresident == null) null else MemberRules.oldPresidentError(keep, position)
    // "Enter a position" is not shown before anything is typed, the button just stays off
    val shownError = if (keep && position.isBlank()) null else error

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Make " + person.name + " president?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (oldPresident == null) {
                    Text("This club has no president yet.", style = BodyStyle)
                } else {
                    OldPresidentChoice(
                        oldPresident = oldPresident,
                        keep = keep,
                        onKeepChange = { choice -> keep = choice },
                        position = position,
                        onPositionChange = { text -> position = text }
                    )
                    if (shownError != null) {
                        Text(shownError, style = ErrorStyle)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(if (keep) position else null) },
                enabled = error == null
            ) { Text("Make President") }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
    )
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
fun AdminClubCommitteePreview() {
    MyApplicationTheme {
        AdminClubCommitteeContent(
            people = listOf(
                ClubMembers("1", "Jane Tan", "20512345", MembershipRole.COMMITTEE, "President", isPresident = true),
                ClubMembers("2", "Ali Rahman", "20598765", MembershipRole.COMMITTEE, "Treasurer"),
                ClubMembers("3", "Mei Lin", "20511111", MembershipRole.MEMBER)
            ),
            loadError = null,
            actions = CommitteeActions(
                addCommittee = { _, _, _, _, done -> done(null) },
                makePresident = { _, _, done -> done(null) },
                removeCommittee = { _, done -> done(null) },
                removeMember = { _, done -> done(null) }
            )
        )
    }
}
