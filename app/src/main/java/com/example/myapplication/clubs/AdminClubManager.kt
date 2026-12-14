package com.example.myapplication.clubs

import com.example.myapplication.clubs.properties.ClubRules
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * The s-CPD office's side of clubs: adding a club with its president, and adding committee members. Only the admin
 * app uses it. The club's president changes everything else, on the committee pages.
 *
 * @property CLUBS Name of the Firestore collection that holds the clubs.
 */
object AdminClubManager {

    private const val CLUBS = "clubs"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    /**
     * Adds a new active club with its first president. The president's student ID is looked up before anything is
     * saved, so a mistyped ID never leaves a club with no president.
     *
     * @param name The club name.
     * @param description What the club is about, or blank.
     * @param logoUrl The club image as base64 text, or blank for none.
     * @param category The club's category, for example Sports, or blank.
     * @param presidentStudentId The student ID of the club's president.
     * @return The new club's id, for example club_4.
     * @throws Exception With the message to show, if the details are not allowed, there is no student with that
     * ID, or the save fails.
     */
    suspend fun createClub(
        name: String,
        description: String,
        logoUrl: String,
        category: String,
        presidentStudentId: String
    ): String {
        val detailsError = ClubRules.newClubError(name, description, logoUrl)
        if (detailsError != null) {
            throw Exception(detailsError)
        }
        val idError = MemberRules.studentIdError(presidentStudentId)
        if (idError != null) {
            throw Exception(idError)
        }
        val presidentUid = MemberManager.findUserByStudentId(presidentStudentId)

        // The new id is the highest club number plus 1. The transaction stops two admins taking the same id.
        val ids = db.collection(CLUBS).get().await().documents.map { doc -> doc.id }
        val clubId = ClubRules.nextClubId(ids)
        val reference = db.collection(CLUBS).document(clubId)
        val data = hashMapOf<String, Any>(
            "name" to name.trim(),
            "description" to description.trim(),
            "logoUrl" to logoUrl.trim(),
            "category" to category.trim(),
            "isActive" to true
        )
        db.runTransaction { transaction ->
            if (transaction.get(reference).exists()) {
                throw IllegalStateException("Another club was just added, please try again")
            }
            transaction.set(reference, data)
            null
        }.await()

        MembershipManager.addMembership(presidentUid, clubId, MembershipRole.COMMITTEE, MemberRules.PRESIDENT)
        MembershipManager.setPresident(clubId, presidentUid)
        return clubId
    }

    /**
     * Adds a student to a club's committee. If isPresident is true, they become the club's president, and the old
     * president, if there is one, is given oldPresidentPosition or taken off the committee. A student already on
     * the committee can only be added again to make them president.
     *
     * @param clubId Id of the club.
     * @param studentId The student ID that was typed.
     * @param position Their position, for example Treasurer. Not used when isPresident is true.
     * @param isPresident True to make them the club's president.
     * @param oldPresidentPosition The old president's new position, or null to take them off the committee. Only
     * used when isPresident is true and the club has a president.
     * @param people Everyone now in the club, to check the committee and find the president.
     * @throws Exception With the message to show, if there is no such student, a position is not allowed, they
     * are already on the committee, or the save fails.
     */
    suspend fun addCommittee(
        clubId: String,
        studentId: String,
        position: String,
        isPresident: Boolean,
        oldPresidentPosition: String?,
        people: List<ClubMembers>
    ) {
        val idError = MemberRules.studentIdError(studentId)
        if (idError != null) {
            throw Exception(idError)
        }
        var savedPosition = MemberRules.DEFAULT_POSITION
        if (isPresident) {
            checkOldPresident(people, oldPresidentPosition)
        } else {
            val positionError = MemberRules.positionError(position)
            if (positionError != null) {
                throw Exception(positionError)
            }
            savedPosition = position.trim()
        }

        val uid = MemberManager.findUserByStudentId(studentId)
        val onCommittee = MemberRules.hasRole(people, uid, MembershipRole.COMMITTEE)
        if (onCommittee && !isPresident) {
            throw Exception("This student is already on the committee")
        }
        if (!onCommittee) {
            MembershipManager.addMembership(uid, clubId, MembershipRole.COMMITTEE, savedPosition)
        }
        if (isPresident) {
            makePresident(clubId, people, uid, oldPresidentPosition)
        }
    }

    /**
     * Makes a committee member the club's president. The old president, if there is one, is given
     * oldPresidentPosition or taken off the committee, in the same write, so the club always has one president.
     *
     * @param clubId Id of the club.
     * @param people Everyone now in the club, to find the president.
     * @param person The committee member who becomes president.
     * @param oldPresidentPosition The old president's new position, or null to take them off the committee.
     * @throws Exception With the message to show, if they are already president, the position is not allowed,
     * or the save fails.
     */
    suspend fun switchPresident(
        clubId: String,
        people: List<ClubMembers>,
        person: ClubMembers,
        oldPresidentPosition: String?
    ) {
        if (MemberRules.isPresident(person)) {
            throw Exception(person.name + " is already the president")
        }
        checkOldPresident(people, oldPresidentPosition)
        makePresident(clubId, people, person.uid, oldPresidentPosition)
    }

    /**
     * Takes someone off the committee. The president can not be taken off until someone else is made president.
     * If they are also a member of the club, they stay a member.
     *
     * @param clubId Id of the club.
     * @param person The committee member.
     * @throws Exception With the message to show, if they are the president or the delete fails.
     */
    suspend fun removeCommittee(clubId: String, person: ClubMembers) {
        val error = MemberRules.removeCommitteeError(person)
        if (error != null) {
            throw Exception(error)
        }
        MembershipManager.removeRole(person.uid, clubId, MembershipRole.COMMITTEE)
    }

    /**
     * Takes a member out of the club. Unlike the president's Remove, the admin's does not stop them joining again.
     * A committee role stays.
     *
     * @param clubId Id of the club.
     * @param person The member.
     * @throws Exception If the delete fails.
     */
    suspend fun removeMember(clubId: String, person: ClubMembers) {
        MembershipManager.removeRole(person.uid, clubId, MembershipRole.MEMBER)
    }

    /**
     * Listens to every club's isActive field, so the admin's clubs list can show active and inactive clubs.
     *
     * @param onChange Called with each club's isActive field by its id, true or false, and null, or an empty map
     * and the error message, each time a club changes.
     * @return A function that stops listening, call it when the page is closed.
     */
    fun listenToActiveFlags(onChange: (Map<String, Boolean>, String?) -> Unit): () -> Unit {
        val listener = db.collection(CLUBS).addSnapshotListener { snapshot, e ->
            if (snapshot == null) {
                onChange(emptyMap(), e?.message)
                return@addSnapshotListener
            }
            val flags = mutableMapOf<String, Boolean>()
            for (doc in snapshot.documents) {
                flags[doc.id] = doc.getBoolean("isActive") == true
            }
            onChange(flags, null)
        }
        return { listener.remove() }
    }

    /**
     * Makes a club active or inactive. Committee members of an inactive club can not switch to Committee.
     *
     * A club made active again starts with no committee and no members: every membership of the club is deleted
     * before it is made active, so the admin then adds a new president. If the memberships can not all be found,
     * nothing is changed.
     *
     * @param clubId Id of the club.
     * @param active True to make it active, false to make it inactive.
     * @throws Exception If the memberships can not be loaded or the save fails.
     */
    suspend fun setActive(clubId: String, active: Boolean) {
        val club = db.collection(CLUBS).document(clubId)
        if (!active) {
            club.update("isActive", false).await()
            return
        }

        // A batch holds at most 500 writes, so the memberships are deleted 400 at a time, then the club is made active
        val references = MembershipManager.getClubMembershipReferences(clubId)
        for (group in references.chunked(400)) {
            val batch = db.batch()
            for (reference in group) {
                batch.delete(reference)
            }
            batch.commit().await()
        }
        club.update("isActive", true).await()
    }

    /**
     * Checks the admin's choice for the old president, when the club has one.
     *
     * @param people Everyone in the club, to find the president.
     * @param oldPresidentPosition The old president's new position, or null to take them off the committee.
     * @throws Exception With the message to show, if the position is not allowed.
     */
    private fun checkOldPresident(people: List<ClubMembers>, oldPresidentPosition: String?) {
        if (MemberRules.presidentOf(people) == null) {
            return
        }
        val error = MemberRules.oldPresidentError(oldPresidentPosition != null, oldPresidentPosition ?: "")
        if (error != null) {
            throw Exception(error)
        }
    }

    /**
     * Makes a user the president, replacing the old president if there is one.
     *
     * @param clubId Id of the club.
     * @param people Everyone in the club, to find the president.
     * @param uid Id of the new president, who must already be on the committee.
     * @param oldPresidentPosition The old president's new position, or null to take them off the committee.
     * @throws Exception If the save fails.
     */
    private suspend fun makePresident(
        clubId: String,
        people: List<ClubMembers>,
        uid: String,
        oldPresidentPosition: String?
    ) {
        val current = MemberRules.presidentOf(people)
        if (current == null) {
            MembershipManager.setPresident(clubId, uid)
        } else if (current.uid != uid) {
            MembershipManager.replacePresident(clubId, current.uid, uid, oldPresidentPosition?.trim())
        }
    }
}
