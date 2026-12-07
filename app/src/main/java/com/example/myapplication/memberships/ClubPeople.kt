package com.example.myapplication.memberships

import com.google.firebase.firestore.FirebaseFirestore

// One person in a club with one of their roles. A person who is committee and member is two of these.
data class ClubPerson(
    val uid: String,
    val name: String,
    val studentId: String,
    val role: MembershipRole,
    // The position saved in the membership, for example Treasurer. Blank if there is none.
    val position: String = ""
)

object ClubPeopleRules {

    /**
     * Params: people, role
     *
     * The people who have this role, in the order they were given.
     */
    fun ofRole(people: List<ClubPerson>, role: MembershipRole): List<ClubPerson> {
        val result = mutableListOf<ClubPerson>()
        for (person in people) {
            if (person.role == role) {
                result.add(person)
            }
        }
        return result
    }

    /**
     * Params: people
     *
     * The people with each uid and role once. The memberships can hold the same role twice for one person,
     * for example one row made by the app and one added by hand, and a list can not show the same key twice.
     */
    fun withoutDuplicates(people: List<ClubPerson>): List<ClubPerson> {
        val result = mutableListOf<ClubPerson>()
        for (person in people) {
            if (!hasRole(result, person.uid, person.role)) {
                result.add(person)
            }
        }
        return result
    }

    /**
     * Params: people, query
     *
     * The people whose name or student ID contains the search text, ignoring capital letters.
     * Empty text keeps everyone.
     */
    fun search(people: List<ClubPerson>, query: String): List<ClubPerson> {
        val text = query.trim()
        if (text.isEmpty()) {
            return people
        }
        val result = mutableListOf<ClubPerson>()
        for (person in people) {
            if (person.name.contains(text, ignoreCase = true) || person.studentId.contains(text, ignoreCase = true)) {
                result.add(person)
            }
        }
        return result
    }

    /**
     * Params: people
     *
     * The people sorted by name, ignoring capital letters.
     */
    fun sortedByName(people: List<ClubPerson>): List<ClubPerson> {
        return people.sortedBy { person -> person.name.lowercase() }
    }

    /**
     * Params: role
     *
     * The text for the Position column.
     */
    fun positionLabel(role: MembershipRole): String {
        if (role == MembershipRole.COMMITTEE) {
            return "Committee"
        }
        if (role == MembershipRole.ADMIN) {
            return "Admin"
        }
        return "Member"
    }

    /**
     * Params: person
     *
     * The text for the Position column: the position saved in the person's membership, for example Treasurer.
     * A membership with no position shows its role instead.
     */
    fun positionText(person: ClubPerson): String {
        if (person.position.isNotBlank()) {
            return person.position.trim()
        }
        return positionLabel(person.role)
    }

    /**
     * Params: people, uid, role
     *
     * True if this person already has the role in the club.
     */
    fun hasRole(people: List<ClubPerson>, uid: String, role: MembershipRole): Boolean {
        for (person in people) {
            if (person.uid == uid && person.role == role) {
                return true
            }
        }
        return false
    }

    /**
     * Params: studentId (what was typed)
     *
     * The message to show if the typed student ID can not be looked up, or null if it can.
     */
    fun studentIdError(studentId: String): String? {
        if (studentId.trim().isEmpty()) {
            return "Enter a student ID"
        }
        return null
    }
}

object ClubPeopleManager {

    private const val USERS = "users"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    /**
     * Params: clubId, result
     *
     * Loads everyone in a club with their name and student ID, one row for each role they have.
     */
    fun loadPeople(clubId: String, result: (List<ClubPerson>, String?) -> Unit) {
        MembershipManager.getClubMembers(clubId) { memberships, error ->
            if (error != null) {
                result(emptyList(), error)
                return@getClubMembers
            }

            val uids = mutableListOf<String>()
            for (membership in memberships) {
                if (!uids.contains(membership.uid)) {
                    uids.add(membership.uid)
                }
            }
            if (uids.isEmpty()) {
                result(emptyList(), null)
                return@getClubMembers
            }

            // The names and student IDs, one read for each user. A read for one user is not a query on the
            // whole users collection, so it works with rules that only let people read their own user, and one
            // user that can not be read only leaves their name as a dash. The error is shown only if no user
            // could be read at all.
            val names = mutableMapOf<String, String>()
            val studentIds = mutableMapOf<String, String>()
            var finished = 0
            var failed = 0
            var userError: String? = null

            val finish = {
                finished += 1
                if (finished == uids.size) {
                    var shownError: String? = null
                    if (failed == uids.size) {
                        shownError = userError
                    }
                    val people = mutableListOf<ClubPerson>()
                    for (membership in memberships) {
                        var name = names[membership.uid]
                        if (name == null) {
                            name = "-"
                        }
                        var studentId = studentIds[membership.uid]
                        if (studentId == null) {
                            studentId = "-"
                        }
                        people.add(ClubPerson(membership.uid, name, studentId, membership.role, membership.position))
                    }
                    result(ClubPeopleRules.sortedByName(ClubPeopleRules.withoutDuplicates(people)), shownError)
                }
            }

            for (uid in uids) {
                db.collection(USERS).document(uid)
                    .get()
                    .addOnSuccessListener { doc ->
                        val name = doc.getString("name")
                        if (name != null) {
                            names[uid] = name
                        }
                        val studentId = doc.get("student_id")
                        if (studentId != null) {
                            studentIds[uid] = studentId.toString()
                        }
                        finish()
                    }
                    .addOnFailureListener { e ->
                        print("Error: $e")
                        userError = e.message
                        failed += 1
                        finish()
                    }
            }
        }
    }

    /**
     * Params: studentId, result (the user's id, or an error message)
     *
     * Looks up a user by student ID. The ID is saved as text for some users and as a number for others,
     * so both are tried.
     */
    fun findUserByStudentId(studentId: String, result: (String?, String?) -> Unit) {
        val text = studentId.trim()
        db.collection(USERS)
            .whereEqualTo("student_id", text)
            .limit(1)
            .get()
            .addOnSuccessListener { textSnapshot ->
                if (!textSnapshot.isEmpty) {
                    result(textSnapshot.documents[0].id, null)
                    return@addOnSuccessListener
                }

                val number = text.toLongOrNull()
                if (number == null) {
                    result(null, "No student with ID $text")
                    return@addOnSuccessListener
                }
                db.collection(USERS)
                    .whereEqualTo("student_id", number)
                    .limit(1)
                    .get()
                    .addOnSuccessListener { numberSnapshot ->
                        if (numberSnapshot.isEmpty) {
                            result(null, "No student with ID $text")
                        } else {
                            result(numberSnapshot.documents[0].id, null)
                        }
                    }
                    .addOnFailureListener { e ->
                        print("Error: $e")
                        result(null, e.message)
                    }
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(null, e.message)
            }
    }

    /**
     * Params: clubId, studentId, role, people (everyone now in the club), result
     *
     * Adds the student with this ID to the club with the role. Says so if there is no such student
     * or they already have the role.
     */
    fun addByStudentId(
        clubId: String,
        studentId: String,
        role: MembershipRole,
        people: List<ClubPerson>,
        result: (Boolean, String?) -> Unit
    ) {
        val error = ClubPeopleRules.studentIdError(studentId)
        if (error != null) {
            result(false, error)
            return
        }

        findUserByStudentId(studentId) { uid, findError ->
            if (uid == null) {
                result(false, findError)
            } else if (ClubPeopleRules.hasRole(people, uid, role)) {
                result(false, "This student is already " + ClubPeopleRules.positionLabel(role).lowercase())
            } else {
                MembershipManager.addMembership(uid, clubId, role, result)
            }
        }
    }

    /**
     * Params: clubId, uid, result
     *
     * Removes a member from the club. Only their member role is removed, a committee role stays.
     */
    fun removeMember(clubId: String, uid: String, result: (Boolean, String?) -> Unit) {
        MembershipManager.leaveClub(uid, clubId, result)
    }
}
