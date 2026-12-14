package com.example.myapplication.clubs

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/**
 * A role a user has in a club. Each role is its own membership document, so a user can be both.
 *
 * MEMBER    - Joined the club.
 * COMMITTEE - Runs the club, one of them is its president.
 * ADMIN     - Looks after the app.
 */
enum class MembershipRole { MEMBER, COMMITTEE, ADMIN }

/**
 * One role of one user in one club, as saved in the memberships collection.
 *
 * @property uid id of the user.
 * @property clubId id of the club.
 * @property role The role.
 * @property position The committee member's position in the club, for example Treasurer. Blank if there is none.
 * @property isPresident True for the club's president, saved as isPresident. Only the president can change the
 * club's details, members and positions.
 */
data class Membership(
    val uid: String,
    val clubId: String,
    val role: MembershipRole,
    val position: String = "",
    val isPresident: Boolean = false
)

/**
 * Reads and saves the memberships of users in clubs: joining and leaving, the committee, positions, the
 * president, and the block on members the president removed.
 *
 * @property MEMBERSHIPS Name of the Firestore collection that holds the memberships.
 * @property USERS Name of the Firestore collection that holds the users.
 * @property BLOCKED_CLUBS Name of the field on a user that holds the clubs the president removed them from, a map
 * of club id to when they can join again, in milliseconds. It is kept after the block ends.
 */
object MembershipManager {

    private const val MEMBERSHIPS = "memberships"
    private const val USERS = "users"
    private const val BLOCKED_CLUBS = "blockedClubs"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    /**
     * Makes the document id of a membership. Each role a user has in a club is its own document.
     *
     * @param clubId id of the club.
     * @param uid id of the user.
     * @param role The role.
     * @return The club id, the user id and the role joined by underscores.
     */
    fun membershipId(clubId: String, uid: String, role: MembershipRole): String {
        return clubId + "_" + uid + "_" + role.name
    }

    /**
     * Turns a saved role name back into a MembershipRole.
     *
     * @param name The role saved in Firestore, for example COMMITTEE.
     * @return The role, or null if it is not one.
     */
    fun roleFromName(name: String?): MembershipRole? {
        if (name == null) {
            return null
        }
        val text = name.trim()
        for (role in MembershipRole.entries) {
            if (role.name.equals(text, ignoreCase = true)) {
                return role
            }
        }
        return null
    }

    /**
     * Builds a Membership from a membership document.
     *
     * @param documentId The membership's document id.
     * @param uidField The uid field, or null if it is missing.
     * @param clubIdField The clubId field, or null if it is missing.
     * @param roleField The role field, or null if it is missing.
     * @param knownClubId The club the document was asked for, if known, so club ids with underscores are read right.
     * @param positionField The position field, or null if it is missing.
     * @param presidentField The isPresident field, or null if it is missing, which means not president.
     * @return The membership, or null if the user, club or role can not be found.
     */
    fun membershipFromDocument(
        documentId: String,
        uidField: String?,
        clubIdField: String?,
        roleField: String?,
        knownClubId: String? = null,
        positionField: String? = null,
        presidentField: Boolean? = null
    ): Membership? {
        var uid = textOrNull(uidField)
        var clubId = textOrNull(clubIdField)
        var role = roleFromName(roleField)

        // The id is clubId_uid_ROLE, the role is after the last underscore
        val lastUnderscore = documentId.lastIndexOf("_")
        if (lastUnderscore > 0) {
            if (role == null) {
                role = roleFromName(documentId.substring(lastUnderscore + 1))
            }

            // What is left is clubId_uid. A known club id says where the club id ends, because club ids can hold underscores.
            val clubAndUser = documentId.substring(0, lastUnderscore)
            var idClubId: String? = null
            var idUid: String? = null
            if (knownClubId != null && clubAndUser.startsWith(knownClubId + "_")) {
                idClubId = knownClubId
                idUid = clubAndUser.substring(knownClubId.length + 1)
            } else {
                val firstUnderscore = clubAndUser.indexOf("_")
                if (firstUnderscore > 0 && firstUnderscore < clubAndUser.length - 1) {
                    idClubId = clubAndUser.substring(0, firstUnderscore)
                    idUid = clubAndUser.substring(firstUnderscore + 1)
                }
            }
            if (clubId == null) {
                clubId = idClubId
            }
            if (uid == null) {
                uid = idUid
            }
        }

        if (uid == null || clubId == null || role == null) {
            return null
        }
        var position = textOrNull(positionField)
        if (position == null) {
            position = ""
        }
        return Membership(uid, clubId, role, position, presidentField == true)
    }

    /**
     * Trims a saved field.
     *
     * @param text The field, or null if it is missing.
     * @return The text without spaces around it, or null if there is none.
     */
    private fun textOrNull(text: String?): String? {
        if (text.isNullOrBlank()) {
            return null
        }
        return text.trim()
    }

    /**
     * Picks the club to act for.
     *
     * @param currentClubId The club used last, or null.
     * @param committeeClubs The clubs the user is committee of.
     * @return The last club if the user is still committee of it, otherwise the first, or null if they are
     * committee of no club.
     */
    fun pickClub(currentClubId: String?, committeeClubs: List<Membership>): String? {
        if (committeeClubs.isEmpty()) {
            return null
        }
        for ((_, clubId) in committeeClubs) {
            if (clubId == currentClubId) {
                return currentClubId
            }
        }
        return committeeClubs[0].clubId
    }

    /**
     * Checks whether one of the user's committee memberships is for a club.
     *
     * @param clubId id of the club.
     * @param committeeClubs The clubs the user is committee of.
     * @return True if the user is committee of this club.
     */
    fun isCommitteeOf(clubId: String, committeeClubs: List<Membership>): Boolean {
        for ((_, clubId1, role) in committeeClubs) {
            if (clubId1 == clubId && role == MembershipRole.COMMITTEE) {
                return true
            }
        }
        return false
    }

    /**
     * Loads every club the user is committee of.
     *
     * @param uid id of the user.
     * @return The user's committee memberships.
     * @throws Exception If the Firestore request fails.
     */
    suspend fun getCommitteeClubs(uid: String): List<Membership> {
        val snapshot = db.collection(MEMBERSHIPS)
            .whereEqualTo("uid", uid)
            .whereEqualTo("role", MembershipRole.COMMITTEE.name)
            .get()
            .await()
        val memberships = mutableListOf<Membership>()
        for (doc in snapshot.documents) {
            val membership = toMembership(doc)
            if (membership != null) {
                memberships.add(membership)
            }
        }
        return memberships
    }

    /**
     * Loads the ids of every club the user belongs to, in any role.
     *
     * @param uid id of the user.
     * @return The club ids.
     * @throws Exception If the Firestore request fails.
     */
    suspend fun getJoinedClubIds(uid: String): Set<String> {
        val snapshot = db.collection(MEMBERSHIPS)
            .whereEqualTo("uid", uid)
            .get()
            .await()
        val clubIds = mutableSetOf<String>()
        for (doc in snapshot.documents) {
            val clubId = doc.getString("clubId")
            if (clubId != null) {
                clubIds.add(clubId)
            }
        }
        return clubIds
    }

    /**
     * Counts the members of every club, for sorting clubs by popularity.
     *
     * @return The number of MEMBER rows by club id.
     * @throws Exception If the Firestore request fails.
     */
    suspend fun getMemberCounts(): Map<String, Int> {
        val snapshot = db.collection(MEMBERSHIPS)
            .whereEqualTo("role", MembershipRole.MEMBER.name)
            .get()
            .await()
        val counts = mutableMapOf<String, Int>()
        for (doc in snapshot.documents) {
            val clubId = doc.getString("clubId")
            if (clubId != null) {
                var count = counts[clubId]
                if (count == null) {
                    count = 0
                }
                counts[clubId] = count + 1
            }
        }
        return counts
    }

    /**
     * Loads every role the user has in a club.
     *
     * @param uid id of the user.
     * @param clubId id of the club.
     * @return The roles.
     * @throws Exception If the Firestore request fails.
     */
    suspend fun getRoles(uid: String, clubId: String): Set<MembershipRole> {
        val snapshot = db.collection(MEMBERSHIPS)
            .whereEqualTo("uid", uid)
            .whereEqualTo("clubId", clubId)
            .get()
            .await()
        val roles = mutableSetOf<MembershipRole>()
        for (doc in snapshot.documents) {
            val role = roleFromName(doc.getString("role"))
            if (role != null) {
                roles.add(role)
            }
        }
        return roles
    }

    /**
     * Loads every role of everyone in a club. A person with two roles appears twice.
     *
     * The memberships are asked for in two ways and joined, each membership once: by the clubId field, and by
     * the start of the document id (the club id and an underscore), so a membership whose clubId field is
     * missing or different is still found through its document id.
     *
     * @param clubId id of the club.
     * @return The memberships.
     * @throws Exception If both Firestore requests fail. If only one fails, the other's memberships are given.
     */
    suspend fun getClubMembers(clubId: String): List<Membership> {
        val found = mutableMapOf<String, Membership>()
        var firstError: Exception? = null
        var failed = 0

        try {
            val byField = db.collection(MEMBERSHIPS)
                .whereEqualTo("clubId", clubId)
                .get()
                .await()
            collectClubMembers(byField, clubId, found)
        } catch (e: Exception) {
            print("Error: $e")
            failed += 1
            firstError = e
        }

        try {
            val prefix = clubId + "_"
            val byId = db.collection(MEMBERSHIPS)
                .orderBy(FieldPath.documentId())
                .startAt(prefix)
                .endAt(prefix + Char(0xF8FF))
                .get()
                .await()
            collectClubMembers(byId, clubId, found)
        } catch (e: Exception) {
            print("Error: $e")
            failed += 1
            if (firstError == null) {
                firstError = e
            }
        }

        val error = firstError
        if (failed == 2 && error != null) {
            throw error
        }
        return found.values.toList()
    }

    /**
     * Finds every membership document of a club, committee and members, by the clubId field and by the start of
     * the document id, the same two ways as getClubMembers. Used when the admin makes a club active again, so it
     * starts with nobody.
     *
     * @param clubId id of the club.
     * @return The documents, each once.
     * @throws Exception If either Firestore request fails, so a club is never made active with old people left in it.
     */
    suspend fun getClubMembershipReferences(clubId: String): List<DocumentReference> {
        val found = mutableMapOf<String, DocumentReference>()
        val byField = db.collection(MEMBERSHIPS)
            .whereEqualTo("clubId", clubId)
            .get()
            .await()
        for (doc in byField.documents) {
            found[doc.id] = doc.reference
        }
        val prefix = clubId + "_"
        val byId = db.collection(MEMBERSHIPS)
            .orderBy(FieldPath.documentId())
            .startAt(prefix)
            .endAt(prefix + Char(0xF8FF))
            .get()
            .await()
        for (doc in byId.documents) {
            found[doc.id] = doc.reference
        }
        return found.values.toList()
    }

    /**
     * Adds the memberships of one club from a search to the ones found so far, each document once.
     *
     * @param snapshot The search's documents.
     * @param clubId id of the club.
     * @param found The memberships found so far, by document id.
     */
    private fun collectClubMembers(snapshot: QuerySnapshot, clubId: String, found: MutableMap<String, Membership>) {
        for (doc in snapshot.documents) {
            val membership = toMembership(doc, clubId)
            if (membership != null && membership.clubId == clubId) {
                found[doc.id] = membership
            }
        }
    }

    /**
     * The user joins a club as a member, saved straight to Firestore. A member the president removed can not
     * join again until the block ends.
     *
     * @param uid id of the user.
     * @param clubId id of the club.
     * @throws Exception If the user is still blocked, with the message to show, or the save fails.
     */
    suspend fun joinClub(uid: String, clubId: String) {
        val blockedUntil = getBlockedUntil(uid, clubId)
        if (MemberRules.isBlocked(blockedUntil, System.currentTimeMillis())) {
            throw Exception(MemberRules.blockedMessage(blockedUntil))
        }
        addMembership(uid, clubId, MembershipRole.MEMBER)
    }

    /**
     * Stops a member the president removed from joining the club again until blockedUntil.
     *
     * @param uid id of the member.
     * @param clubId id of the club.
     * @param blockedUntil When they can join again, in milliseconds.
     * @throws Exception If the save fails.
     */
    suspend fun blockFromClub(uid: String, clubId: String, blockedUntil: Long) {
        // Saved on the user, in blockedClubs: each club's id and when they can join it again. Merged, so the
        // user's other details and their blocks from other clubs are kept.
        val blockedClubs = hashMapOf<String, Any>(clubId to blockedUntil)
        val data = hashMapOf<String, Any>(BLOCKED_CLUBS to blockedClubs)
        db.collection(USERS).document(uid)
            .set(data, SetOptions.merge())
            .await()
    }

    /**
     * Reads when the user can join the club again, from the user's blockedClubs.
     *
     * @param uid id of the user.
     * @param clubId id of the club.
     * @return The time in milliseconds. 0 if they were never removed, or if the block can not be read, so a
     * failed read does not stop someone joining.
     */
    suspend fun getBlockedUntil(uid: String, clubId: String): Long {
        try {
            val doc = db.collection(USERS).document(uid)
                .get()
                .await()
            val blockedClubs = doc.get(BLOCKED_CLUBS)
            if (blockedClubs is Map<*, *>) {
                val saved = blockedClubs[clubId]
                if (saved is Number) {
                    return saved.toLong()
                }
            }
        } catch (e: Exception) {
            print("Error: $e")
        }
        return 0L
    }

    /**
     * Deletes every membership of this user in this club with this role, for example a student leaving a club
     * as a member.
     * Other roles of the same user are not touched, so a committee role stays when the member role is removed.
     *
     * @param uid id of the user.
     * @param clubId id of the club.
     * @param role The role to take away.
     * @throws Exception If the delete fails.
     */
    suspend fun removeRole(uid: String, clubId: String, role: MembershipRole) {
        val toDelete = findRoleDocuments(uid, clubId, role).toMutableMap()
        // The one id that membershipId makes is deleted too, in case the searches missed it
        toDelete[membershipId(clubId, uid, role)] = db.collection(MEMBERSHIPS).document(membershipId(clubId, uid, role))
        val batch = db.batch()
        for (reference in toDelete.values) {
            batch.delete(reference)
        }
        batch.commit().await()
    }

    /**
     * Finds every membership document of this user in this club with this role, wherever it is saved: by the
     * start of the document id (club id, user id and an underscore) and by the uid and clubId fields.
     * A search that fails is skipped.
     *
     * @param uid id of the user.
     * @param clubId id of the club.
     * @param role The role.
     * @return The documents by their id, empty if none are found.
     */
    private suspend fun findRoleDocuments(
        uid: String,
        clubId: String,
        role: MembershipRole
    ): Map<String, DocumentReference> {
        val found = mutableMapOf<String, DocumentReference>()

        try {
            val byField = db.collection(MEMBERSHIPS)
                .whereEqualTo("uid", uid)
                .whereEqualTo("clubId", clubId)
                .get()
                .await()
            collectRoleDocuments(byField, uid, clubId, role, found)
        } catch (e: Exception) {
            print("Error: $e")
        }

        try {
            val prefix = clubId + "_" + uid + "_"
            val byId = db.collection(MEMBERSHIPS)
                .orderBy(FieldPath.documentId())
                .startAt(prefix)
                .endAt(prefix + Char(0xF8FF))
                .get()
                .await()
            collectRoleDocuments(byId, uid, clubId, role, found)
        } catch (e: Exception) {
            print("Error: $e")
        }

        return found
    }

    /**
     * Adds the documents from a search that are this user's role in this club to the ones found so far.
     *
     * @param snapshot The search's documents.
     * @param uid id of the user.
     * @param clubId id of the club.
     * @param role The role.
     * @param found The documents found so far, by document id.
     */
    private fun collectRoleDocuments(
        snapshot: QuerySnapshot,
        uid: String,
        clubId: String,
        role: MembershipRole,
        found: MutableMap<String, DocumentReference>
    ) {
        for (doc in snapshot.documents) {
            val membership = toMembership(doc, clubId)
            if (membership != null && membership.uid == uid && membership.clubId == clubId && membership.role == role) {
                found[doc.id] = doc.reference
            }
        }
    }

    /**
     * Checks the isPresident field of the user's committee membership in the club, for the club page Edit.
     * The club's memberships are found the same way as the members page finds them, so both agree on who is
     * president.
     *
     * @param uid id of the user.
     * @param clubId id of the club.
     * @return True if they are the club's president.
     * @throws Exception If the memberships can not be loaded.
     */
    suspend fun isPresidentOf(uid: String, clubId: String): Boolean {
        for ((uid1, _, role, _, isPresident) in getClubMembers(clubId)) {
            if (uid1 == uid && role == MembershipRole.COMMITTEE && isPresident) {
                return true
            }
        }
        return false
    }

    /**
     * Saves a new position on the user's committee membership in the club.
     *
     * @param uid id of the committee member.
     * @param clubId id of the club.
     * @param position The new position.
     * @throws Exception If they are not on the committee, or the save fails.
     */
    suspend fun updatePosition(uid: String, clubId: String, position: String) {
        val references = findRoleDocuments(uid, clubId, MembershipRole.COMMITTEE)
        if (references.isEmpty()) {
            throw Exception("This student is not on the committee")
        }
        val batch = db.batch()
        for (reference in references.values) {
            batch.update(reference, "position", position)
        }
        batch.commit().await()
    }

    /**
     * Makes toUid the president and gives fromUid their new position, both in one write so either both change
     * or neither does.
     *
     * @param clubId id of the club.
     * @param fromUid id of the president now.
     * @param toUid id of the next president.
     * @param fromNewPosition The old president's position afterwards.
     * @throws Exception If either is not on the committee, or the save fails.
     */
    suspend fun passPresidency(clubId: String, fromUid: String, toUid: String, fromNewPosition: String) {
        val fromReferences = findRoleDocuments(fromUid, clubId, MembershipRole.COMMITTEE)
        val toReferences = findRoleDocuments(toUid, clubId, MembershipRole.COMMITTEE)
        if (fromReferences.isEmpty() || toReferences.isEmpty()) {
            throw Exception("Could not find both committee members")
        }
        val batch = db.batch()
        for (reference in toReferences.values) {
            batch.update(reference, "isPresident", true, "position", MemberRules.PRESIDENT)
        }
        for (reference in fromReferences.values) {
            batch.update(reference, "isPresident", false, "position", fromNewPosition)
        }
        batch.commit().await()
    }

    /**
     * For the admin: makes toUid the president, and either gives the old president a new committee position or
     * takes them off the committee. Everything is saved in one write, so the club never has two presidents or none.
     * A member role of the old president is not touched.
     *
     * @param clubId id of the club.
     * @param fromUid id of the president now.
     * @param toUid id of the next president, who must be on the committee.
     * @param fromNewPosition The old president's new position, or null to take them off the committee.
     * @throws Exception If either is not on the committee, or the save fails.
     */
    suspend fun replacePresident(clubId: String, fromUid: String, toUid: String, fromNewPosition: String?) {
        val fromReferences = findRoleDocuments(fromUid, clubId, MembershipRole.COMMITTEE)
        val toReferences = findRoleDocuments(toUid, clubId, MembershipRole.COMMITTEE)
        if (fromReferences.isEmpty() || toReferences.isEmpty()) {
            throw Exception("Could not find both committee members")
        }
        val batch = db.batch()
        for (reference in toReferences.values) {
            batch.update(reference, "isPresident", true, "position", MemberRules.PRESIDENT)
        }
        for (reference in fromReferences.values) {
            if (fromNewPosition == null) {
                batch.delete(reference)
            } else {
                batch.update(reference, "isPresident", false, "position", fromNewPosition)
            }
        }
        batch.commit().await()
    }

    /**
     * For the admin makes this committee member the club's president (isPresident true, position President).
     * Anyone who was president before is strip of the role and becomes a committee member, so the club has one
     * president.
     *
     * @param clubId id of the club.
     * @param uid id of the new president, who must be on the committee.
     * @throws Exception If they are not on the committee, or the save fails.
     */
    suspend fun setPresident(clubId: String, uid: String) {
        val newReferences = findRoleDocuments(uid, clubId, MembershipRole.COMMITTEE)
        if (newReferences.isEmpty()) {
            throw Exception("The new president must be on the committee")
        }
        val snapshot = db.collection(MEMBERSHIPS)
            .whereEqualTo("clubId", clubId)
            .get()
            .await()
        val batch = db.batch()
        for (doc in snapshot.documents) {
            val membership = toMembership(doc, clubId)
            if (membership != null && membership.uid != uid && membership.role == MembershipRole.COMMITTEE &&
                membership.isPresident
            ) {
                batch.update(doc.reference, "isPresident", false, "position", MemberRules.DEFAULT_POSITION)
            }
        }
        for (reference in newReferences.values) {
            batch.update(reference, "isPresident", true, "position", MemberRules.PRESIDENT)
        }
        batch.commit().await()
    }

    /**
     * Adds one role for a user in a club. The document holds clubId, role and uid, and the position when there
     * is one.
     *
     * @param uid id of the user.
     * @param clubId id of the club.
     * @param role The role.
     * @param position The position, for example Treasurer, or blank for none.
     * @throws Exception If the save fails.
     */
    suspend fun addMembership(uid: String, clubId: String, role: MembershipRole, position: String = "") {
        val data = hashMapOf<String, Any>(
            "clubId" to clubId,
            "role" to role.name,
            "uid" to uid
        )
        if (position.isNotBlank()) {
            data["position"] = position.trim()
        }
        db.collection(MEMBERSHIPS).document(membershipId(clubId, uid, role))
            .set(data)
            .await()
    }

    /**
     * Looks up club names from the clubs collection.
     *
     * @param clubIds Ids of the clubs, at most 30 are looked up.
     * @return Each club's name by its id.
     * @throws Exception If the Firestore request fails.
     */
    suspend fun getClubNames(clubIds: List<String>): Map<String, String> {
        val names = mutableMapOf<String, String>()
        if (clubIds.isEmpty()) {
            return names
        }
        val snapshot = db.collection("clubs")
            .whereIn(FieldPath.documentId(), clubIds.take(30))
            .get()
            .await()
        for (doc in snapshot.documents) {
            val name = doc.getString("name")
            if (name != null) {
                names[doc.id] = name
            }
        }
        return names
    }

    /**
     * Turns a membership document into a Membership, reading from its id what its fields do not say.
     *
     * @param doc The membership document.
     * @param knownClubId The club the document was asked for, if known.
     * @return The membership, or null if it can not be read.
     */
    private fun toMembership(doc: DocumentSnapshot, knownClubId: String? = null): Membership? {
        return membershipFromDocument(
            documentId = doc.id,
            uidField = doc.getString("uid"),
            clubIdField = doc.getString("clubId"),
            roleField = doc.getString("role"),
            knownClubId = knownClubId,
            positionField = doc.getString("position"),
            presidentField = doc.getBoolean("isPresident")
        )
    }
}
