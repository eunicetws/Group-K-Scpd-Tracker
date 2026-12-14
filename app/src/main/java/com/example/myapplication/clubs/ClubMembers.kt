package com.example.myapplication.clubs

import com.example.myapplication.Filter
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.tasks.await

/**
 * One person in a club with one of their roles. A person who is committee and member is two of these.
 *
 * @property uid id of the user.
 * @property name The user's name, or a dash if it can not be read.
 * @property studentId The user's student ID, or a dash if it can not be read.
 * @property role Their role in the club for this row.
 * @property position The position saved in the membership, for example Treasurer. Blank if there is none.
 * @property isPresident True for the club's president, from the membership's isPresident field.
 */
data class ClubMembers(
    val uid: String,
    val name: String,
    val studentId: String,
    val role: MembershipRole,
    val position: String = "",
    val isPresident: Boolean = false
)

/**
 * Rules for the people of a club that do not need Firebase, so they can be unit tested: the lists of the
 * committee and members, positions, the president, and the block on removed members until September.
 *
 * @property MAX_POSITION_LENGTH The longest position a committee member can have.
 * @property PRESIDENT The position shown for the president. Who is president is decided by isPresident,
 * not by this text.
 * @property DEFAULT_POSITION The position given to a president who passes the presidency on, if they do not
 * pick another.
 * @property UNBLOCK_MONTH The month a removed member can join the club again, the start of the new
 * academic year.
 */
object MemberRules {

    /**
     * Keeps the people who have one role.
     *
     * @param people The people to look through.
     * @param role The role to keep.
     * @return The people who have this role, in the order they were given.
     */
    fun ofRole(people: List<ClubMembers>, role: MembershipRole): List<ClubMembers> {
        val result = mutableListOf<ClubMembers>()
        for (person in people) {
            if (person.role == role) {
                result.add(person)
            }
        }
        return result
    }

    /**
     * Keeps each person and role once.
     * The memberships can hold the same role twice for one person and a list can not show the same key twice.
     * When one of the two has a position and the other does not, the one with the position is kept, so the position still shows whichever row Firestore gives first.
     *
     * @param people The people, possibly with a person and role twice.
     * @return The people with each uid and role once.
     */
    fun withoutDuplicates(people: List<ClubMembers>): List<ClubMembers> {
        val result = mutableListOf<ClubMembers>()
        for (person in people) {
            var index = -1
            for (i in result.indices) {
                if (result[i].uid == person.uid && result[i].role == person.role) {
                    index = i
                }
            }
            if (index == -1) {
                result.add(person)
            } else if (result[index].position.isBlank() && person.position.isNotBlank()) {
                result[index] = person
            }
        }
        return result
    }

    /**
     * Gets the name of a role, for the Position column of someone with no position.
     *
     * @param role The role.
     * @return Committee, Admin or Member.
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
     * Gets the text for the Position column.
     *
     * @param person The person.
     * @return The position saved in their membership, for example Treasurer, or their role if there is none.
     */
    fun positionText(person: ClubMembers): String {
        if (person.position.isNotBlank()) {
            return person.position.trim()
        }
        return positionLabel(person.role)
    }

    /**
     * Checks whether someone already has a role in the club.
     *
     * @param people Everyone in the club.
     * @param uid id of the user.
     * @param role The role.
     * @return True if this person already has the role.
     */
    fun hasRole(people: List<ClubMembers>, uid: String, role: MembershipRole): Boolean {
        for ((uid1, _, _, role1) in people) {
            if (uid1 == uid && role1 == role) {
                return true
            }
        }
        return false
    }

    /**
     * Checks the student ID typed in the Add popup before it is looked up.
     *
     * @param studentId What was typed.
     * @return The message to show, or null if it can be looked up.
     */
    fun studentIdError(studentId: String): String? {
        if (studentId.trim().isEmpty()) {
            return "Enter a student ID"
        }
        return null
    }

    const val MAX_POSITION_LENGTH = 30

    /**
     * Checks the position of a committee member.
     *
     * @param position What was typed, for example Treasurer.
     * @return The message to show, or null if the position can be saved.
     */
    fun positionError(position: String): String? {
        val trimmed = position.trim()
        if (trimmed.isEmpty()) {
            return "Enter a position"
        }
        if (trimmed.length > MAX_POSITION_LENGTH) {
            return "The position can be at most $MAX_POSITION_LENGTH characters"
        }
        return null
    }

    const val PRESIDENT = "President"

    const val DEFAULT_POSITION = "Committee member"

    /**
     * Checks whether someone is the club's president.
     *
     * @param person The person.
     * @return True if they are on the committee and their membership has isPresident set to true.
     */
    fun isPresident(person: ClubMembers): Boolean {
        return person.role == MembershipRole.COMMITTEE && person.isPresident
    }

    /**
     * Finds the club's president.
     *
     * @param people Everyone in the club.
     * @return The president, or null if the admin has not set one yet.
     */
    fun presidentOf(people: List<ClubMembers>): ClubMembers? {
        for (person in people) {
            if (isPresident(person)) {
                return person
            }
        }
        return null
    }

    /**
     * Checks whether a user can add, remove and edit the club's members and positions, and change the club's
     * details. Only the president can. A club with no president can not be changed until the admin sets one.
     *
     * @param people Everyone in the club.
     * @param uid id of the logged in user, or null if nobody is logged in.
     * @return True if this user is the club's president.
     */
    fun canManage(people: List<ClubMembers>, uid: String?): Boolean {
        if (uid == null) {
            return false
        }
        val president = presidentOf(people)
        return president != null && president.uid == uid
    }

    /**
     * Checks whether the admin can take someone off the committee. The president can not be taken off, so a club
     * always has a president: another committee member has to be made president first.
     *
     * @param person The committee member.
     * @return The message to show, or null if they can be taken off.
     */
    fun removeCommitteeError(person: ClubMembers): String? {
        if (isPresident(person)) {
            return "Make another committee member president first"
        }
        return null
    }

    /**
     * Checks what the admin chose for the old president when the presidency moves to someone else.
     *
     * @param keepOnCommittee True to keep them on the committee, false to take them off it.
     * @param position Their new position, only used when they stay on the committee.
     * @return The message to show, or null if the choice can be saved.
     */
    fun oldPresidentError(keepOnCommittee: Boolean, position: String): String? {
        if (!keepOnCommittee) {
            return null
        }
        if (position.trim().equals(PRESIDENT, ignoreCase = true)) {
            return "Pick a position other than President"
        }
        return positionError(position)
    }

    const val UNBLOCK_MONTH = Calendar.SEPTEMBER

    /**
     * Works out when a removed member can join the club again after next semester starts ( 1 sep) after they were
     * removed.
     *
     * @param removedAt When the member was removed, in milliseconds.
     * @param zone Time zone used to work out the date.
     * @return The start of that 1 September, in milliseconds.
     */
    fun blockedUntil(removedAt: Long, zone: TimeZone = TimeZone.getDefault()): Long {
        val calendar = Calendar.getInstance(zone)
        calendar.timeInMillis = removedAt
        var year = calendar.get(Calendar.YEAR)
        if (calendar.get(Calendar.MONTH) >= UNBLOCK_MONTH) {
            year += 1
        }
        calendar.clear()
        calendar.set(year, UNBLOCK_MONTH, 1, 0, 0, 0)
        return calendar.timeInMillis
    }

    /**
     * Checks whether a removed member still can not join the club.
     *
     * @param blockedUntil When they can join again, in milliseconds. 0 means they were never blocked.
     * @param now The current time in milliseconds.
     * @return True if they are still blocked.
     */
    fun isBlocked(blockedUntil: Long, now: Long): Boolean {
        return blockedUntil > now
    }

    /**
     * Writes the date a removed member can join again.
     *
     * @param blockedUntil When they can join again, in milliseconds.
     * @param zone Time zone used to work out the year.
     * @return The date, for example 1 September 2027.
     */
    fun unblockDateText(blockedUntil: Long, zone: TimeZone = TimeZone.getDefault()): String {
        val calendar = Calendar.getInstance(zone)
        calendar.timeInMillis = blockedUntil
        return "1 September " + calendar.get(Calendar.YEAR)
    }

    /**
     * Makes the message shown when a removed member taps Join before the block ends.
     *
     * @param blockedUntil When they can join again, in milliseconds.
     * @param zone Time zone used to work out the year.
     * @return The message to show.
     */
    fun blockedMessage(blockedUntil: Long, zone: TimeZone = TimeZone.getDefault()): String {
        return "You were removed from this club and can join again from " + unblockDateText(blockedUntil, zone)
    }
}

/**
 * Loads the people of a club and saves the changes the president makes to them in Firestore.
 *
 * @property USERS Name of the Firestore collection that holds the users.
 */
object MemberManager {

    private const val USERS = "users"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    /**
     * Loads everyone in a club with their name and student ID, one row for each role they have.
     *
     * @param clubId id of the club.
     * @return The people sorted by name.
     * @throws Exception If the memberships can not be loaded, or nobody's user could be read.
     */
    suspend fun loadMember(clubId: String): List<ClubMembers> {
        val memberships = MembershipManager.getClubMembers(clubId)

        val uids = mutableListOf<String>()
        for ((uid) in memberships) {
            if (!uids.contains(uid)) {
                uids.add(uid)
            }
        }
        if (uids.isEmpty()) {
            return emptyList()
        }

        // Get each person's name and student ID by reading their user document one at a time.
        // If one person can not be read, their name and student ID show as "-".
        // An error is only shown if nobody could be read.
        val names = mutableMapOf<String, String>()
        val studentIds = mutableMapOf<String, String>()
        var failed = 0
        var userError: Exception? = null
        for (uid in uids) {
            try {
                val doc = db.collection(USERS).document(uid).get().await()
                val name = doc.getString("name")
                if (name != null) {
                    names[uid] = name
                }
                val studentId = doc.get("student_id")
                if (studentId != null) {
                    studentIds[uid] = studentId.toString()
                }
            } catch (e: Exception) {
                print("Error: $e")
                userError = e
                failed += 1
            }
        }
        val error = userError
        if (failed == uids.size && error != null) {
            throw error
        }

        val people = mutableListOf<ClubMembers>()
        for ((uid, _, role, position, isPresident) in memberships) {
            var name = names[uid]
            if (name == null) {
                name = "-"
            }
            var studentId = studentIds[uid]
            if (studentId == null) {
                studentId = "-"
            }
            people.add(ClubMembers(uid, name, studentId, role, position, isPresident))
        }
        return Filter.sortByText(MemberRules.withoutDuplicates(people), true) { person -> person.name }
    }

    /**
     * Looks up a user by student ID. The ID is saved as text for some users and as a number for others,
     * so both are tried.
     *
     * @param studentId The student ID that was typed.
     * @return The user's id.
     * @throws Exception If there is no student with this ID, or the Firestore request fails.
     */
    suspend fun findUserByStudentId(studentId: String): String {
        val text = studentId.trim()
        val textSnapshot = db.collection(USERS)
            .whereEqualTo("student_id", text)
            .limit(1)
            .get()
            .await()
        if (!textSnapshot.isEmpty) {
            return textSnapshot.documents[0].id
        }

        val number = text.toLongOrNull() ?: throw Exception("No student with ID $text")
        val numberSnapshot = db.collection(USERS)
            .whereEqualTo("student_id", number)
            .limit(1)
            .get()
            .await()
        if (numberSnapshot.isEmpty) {
            throw Exception("No student with ID $text")
        }
        return numberSnapshot.documents[0].id
    }

    /**
     * Adds the student with this ID to the club with the role and position.
     *
     * @param clubId id of the club.
     * @param studentId The student ID that was typed.
     * @param role The role to give them.
     * @param people Everyone now in the club, to check they do not already have the role.
     * @param position Their position, for example Treasurer, needed for a committee member.
     * @throws Exception With the message to show, if there is no such student, they already have the role,
     * a committee member has no position, or the save fails.
     */
    suspend fun addByStudentId(
        clubId: String,
        studentId: String,
        role: MembershipRole,
        people: List<ClubMembers>,
        position: String
    ) {
        val error = MemberRules.studentIdError(studentId)
        if (error != null) {
            throw Exception(error)
        }
        if (role == MembershipRole.COMMITTEE) {
            val positionError = MemberRules.positionError(position)
            if (positionError != null) {
                throw Exception(positionError)
            }
        }

        val uid = findUserByStudentId(studentId)
        if (MemberRules.hasRole(people, uid, role)) {
            throw Exception("This student is already " + MemberRules.positionLabel(role).lowercase())
        }
        MembershipManager.addMembership(uid, clubId, role, position)
    }

    /**
     * Changes a committee member's position, for example from Secretary to Treasurer.
     * It can not be changed to President, see passPresidency.
     *
     * @param clubId id of the club.
     * @param person The committee member.
     * @param position Their new position.
     * @throws Exception With the message to show, if the position is not allowed, they are the president,
     * or the save fails.
     */
    suspend fun editPosition(clubId: String, person: ClubMembers, position: String) {
        val error = MemberRules.positionError(position)
        if (error != null) {
            throw Exception(error)
        }
        if (MemberRules.isPresident(person)) {
            throw Exception("The president's position changes when they pass the presidency on")
        }
        MembershipManager.updatePosition(person.uid, clubId, position.trim())
    }

    /**
     * Takes someone off the committee. If they are also a member of the club, they stay a member.
     * The president can not be taken off, they pass the presidency on first.
     *
     * @param clubId id of the club.
     * @param person The committee member.
     * @throws Exception With the message to show, if they are the president or the delete fails.
     */
    suspend fun removeFromCommittee(clubId: String, person: ClubMembers) {
        if (MemberRules.isPresident(person)) {
            throw Exception("The president can not be taken off the committee")
        }
        MembershipManager.removeRole(person.uid, clubId, MembershipRole.COMMITTEE)
    }

    /**
     * Hands the presidency to another committee member. Both positions are saved together, so the club
     * never has two presidents or none.
     *
     * @param clubId id of the club.
     * @param people Everyone in the club, to check fromUid is the president.
     * @param fromUid id of the president now.
     * @param to The committee member who will be the next president.
     * @param newPosition The old president's position afterwards.
     * @throws Exception With the message to show, if fromUid is not the president, to is not another
     * committee member, the position is not allowed, or the save fails.
     */
    suspend fun passPresidency(
        clubId: String,
        people: List<ClubMembers>,
        fromUid: String,
        to: ClubMembers,
        newPosition: String
    ) {
        if (!MemberRules.canManage(people, fromUid)) {
            throw Exception("Only the president can pass the presidency on")
        }
        if (to.role != MembershipRole.COMMITTEE || to.uid == fromUid) {
            throw Exception("Pick a committee")
        }
        val error = MemberRules.positionError(newPosition)
        if (error != null) {
            throw Exception(error)
        }
        MembershipManager.replacePresident(clubId, fromUid, to.uid, newPosition.trim())
    }

    /**
     * Removes a member from the club. Only their member role is removed, a committee role stays.
     * They are blocked from joining again until the next 1 September (see MemberRules.blockedUntil).
     *
     * @param clubId id of the club.
     * @param uid id of the member.
     * @throws Exception If the delete fails, or they were removed but the block could not be saved.
     */
    suspend fun removeMember(clubId: String, uid: String) {
        MembershipManager.removeRole(uid, clubId, MembershipRole.MEMBER)
        val until = MemberRules.blockedUntil(System.currentTimeMillis())
        try {
            MembershipManager.blockFromClub(uid, clubId, until)
        } catch (e: Exception) {
            throw Exception("Removed from the club, but is not blocked " + e.message)
        }
    }
}
