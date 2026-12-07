package com.example.myapplication.memberships

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot

enum class MembershipRole { MEMBER, COMMITTEE, ADMIN }

data class Membership(
    val uid: String,
    val clubId: String,
    val role: MembershipRole,
    // The committee member's position in the club, for example Treasurer. Blank if there is none.
    val position: String = ""
)

object MembershipManager {

    private const val MEMBERSHIPS = "memberships"

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    /**
     * Params: clubId, uid, role
     *
     * The membership document id. Each role a user has in a club is its own document.
     */
    fun membershipId(clubId: String, uid: String, role: MembershipRole): String {
        return clubId + "_" + uid + "_" + role.name
    }

    /**
     * Params: name (role saved in Firestore)
     *
     * Turns a saved role name back into a MembershipRole, or null if it is not one.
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
     * Params: documentId (the membership's primary key), uidField, clubIdField, roleField (what the document
     * says, null if missing), knownClubId (the club the document was asked for, if known)
     *
     * Builds a Membership from a membership document. The document id is made by membershipId, the club id,
     * the user id and the role joined by underscores, so it holds the same three things as the fields. Any
     * field that is missing or blank is read from the id, so a membership saved by hand with only some of its
     * fields is still found. A field that is there is used as it is. Null if one of the three can not be found.
     */
    fun membershipFromDocument(
        documentId: String,
        uidField: String?,
        clubIdField: String?,
        roleField: String?,
        knownClubId: String? = null,
        positionField: String? = null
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
        return Membership(uid, clubId, role, position)
    }

    // The text without spaces around it, or null if there is none
    private fun textOrNull(text: String?): String? {
        if (text == null || text.isBlank()) {
            return null
        }
        return text.trim()
    }

    /**
     * Params: currentClubId (club used last, may be null), committeeClubs
     *
     * Picks the club to act for: the last one if the user is still committee of it, otherwise the first.
     * Null if the user is committee of no club.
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
     * Params: clubId, committeeClubs (the clubs the user is committee of)
     *
     * True if one of the user's committee memberships is for this club.
     */
    fun isCommitteeOf(clubId: String, committeeClubs: List<Membership>): Boolean {
        for (membership in committeeClubs) {
            if (membership.clubId == clubId && membership.role == MembershipRole.COMMITTEE) {
                return true
            }
        }
        return false
    }

    /**
     * Params: uid, result
     *
     * Loads every club the user is committee of.
     */
    fun getCommitteeClubs(uid: String, result: (List<Membership>, String?) -> Unit) {
        db.collection(MEMBERSHIPS)
            .whereEqualTo("uid", uid)
            .whereEqualTo("role", MembershipRole.COMMITTEE.name)
            .get()
            .addOnSuccessListener { snapshot ->
                val memberships = mutableListOf<Membership>()
                for (doc in snapshot.documents) {
                    val membership = toMembership(doc)
                    if (membership != null) {
                        memberships.add(membership)
                    }
                }
                result(memberships, null)
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(emptyList(), e.message)
            }
    }

    /**
     * Params: uid, result
     *
     * Loads the ids of every club the user belongs to
     */
    fun getJoinedClubIds(uid: String, result: (Set<String>) -> Unit) {
        db.collection(MEMBERSHIPS)
            .whereEqualTo("uid", uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val clubIds = mutableSetOf<String>()
                for (doc in snapshot.documents) {
                    val clubId = doc.getString("clubId")
                    if (clubId != null) {
                        clubIds.add(clubId)
                    }
                }
                result(clubIds)
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(emptySet())
            }
    }

    /**
     * Params: result
     *
     * Counts the members of every club, as club id to number of MEMBER rows, for sorting clubs by popularity.
     */
    fun getMemberCounts(result: (Map<String, Int>) -> Unit) {
        db.collection(MEMBERSHIPS)
            .whereEqualTo("role", MembershipRole.MEMBER.name)
            .get()
            .addOnSuccessListener { snapshot ->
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
                result(counts)
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(emptyMap())
            }
    }

    /**
     * Params: uid, clubId, result (true if committee, and an error message if it could not be checked)
     *
     * The one check for being committee of a club. It loads the clubs the user is committee of, the
     * same list used to switch to committee, and looks for this club in it.
     */
    fun checkCommittee(uid: String, clubId: String, result: (Boolean, String?) -> Unit) {
        getCommitteeClubs(uid) { committeeClubs, error ->
            if (error != null) {
                result(false, error)
            } else {
                result(isCommitteeOf(clubId, committeeClubs), null)
            }
        }
    }

    /**
     * Params: uid, clubId, result
     *
     * True if the user is committee of the club. Uses the same check as checkCommittee.
     */
    fun isCommittee(uid: String, clubId: String, result: (Boolean) -> Unit) {
        checkCommittee(uid, clubId) { isCommittee, _ ->
            result(isCommittee)
        }
    }

    /**
     * Params: uid, clubId, result
     *
     * Loads every role the user has in a club
     */
    fun getRoles(uid: String, clubId: String, result: (Set<MembershipRole>) -> Unit) {
        db.collection(MEMBERSHIPS)
            .whereEqualTo("uid", uid)
            .whereEqualTo("clubId", clubId)
            .get()
            .addOnSuccessListener { snapshot ->
                val roles = mutableSetOf<MembershipRole>()
                for (doc in snapshot.documents) {
                    val role = roleFromName(doc.getString("role"))
                    if (role != null) {
                        roles.add(role)
                    }
                }
                result(roles)
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(emptySet())
            }
    }

    /**
     * Params: clubId, result
     *
     * Loads every role of everyone in a club. A person with two roles appears twice.
     */
    fun getClubMembers(clubId: String, result: (List<Membership>, String?) -> Unit) {
        // Ask for the club's memberships in two ways and join the answers, each membership once. By the clubId
        // field, and by the start of the document id (the club id and an underscore), so a membership whose
        // clubId field is missing or different is still found through its primary key.
        val found = mutableMapOf<String, Membership>()
        var finished = 0
        var failed = 0
        var firstError: String? = null

        val finish = {
            finished += 1
            if (finished == 2) {
                var error: String? = null
                if (failed == 2) {
                    error = firstError
                }
                result(found.values.toList(), error)
            }
        }

        val collect: (QuerySnapshot) -> Unit = { snapshot ->
            for (doc in snapshot.documents) {
                val membership = toMembership(doc, clubId)
                if (membership != null && membership.clubId == clubId) {
                    found[doc.id] = membership
                }
            }
        }

        db.collection(MEMBERSHIPS)
            .whereEqualTo("clubId", clubId)
            .get()
            .addOnSuccessListener { snapshot ->
                collect(snapshot)
                finish()
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                failed += 1
                firstError = e.message
                finish()
            }

        val prefix = clubId + "_"
        db.collection(MEMBERSHIPS)
            .orderBy(FieldPath.documentId())
            .startAt(prefix)
            .endAt(prefix + "")
            .get()
            .addOnSuccessListener { snapshot ->
                collect(snapshot)
                finish()
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                failed += 1
                if (firstError == null) {
                    firstError = e.message
                }
                finish()
            }
    }

    /**
     * Params: uid, clubId, result
     *
     * The user joins a club as a member, saved straight to Firestore.
     */
    fun joinClub(uid: String, clubId: String, result: (Boolean, String?) -> Unit) {
        addMembership(uid, clubId, MembershipRole.MEMBER, result)
    }

    /**
     * Params: uid, clubId, result
     *
     * The user leaves a club as a member. Deletes their member document, so committee.
     */
    fun leaveClub(uid: String, clubId: String, result: (Boolean, String?) -> Unit) {
        removeRole(uid, clubId, MembershipRole.MEMBER, result)
    }

    /**
     * Params: uid, clubId, role, result
     *
     * Deletes every membership of this user in this club with this role, wherever it is saved. They are found
     * by the start of the document id (club id, user id and an underscore) and by the uid and clubId fields,
     * the same ways the club's memberships are found, and the one id that membershipId makes is deleted too.
     * Other roles of the same user are not touched.
     */
    fun removeRole(uid: String, clubId: String, role: MembershipRole, result: (Boolean, String?) -> Unit) {
        val toDelete = mutableMapOf<String, DocumentReference>()
        toDelete[membershipId(clubId, uid, role)] = db.collection(MEMBERSHIPS).document(membershipId(clubId, uid, role))
        var finished = 0

        val collect: (QuerySnapshot) -> Unit = { snapshot ->
            for (doc in snapshot.documents) {
                val membership = toMembership(doc, clubId)
                if (membership != null && membership.uid == uid && membership.clubId == clubId && membership.role == role) {
                    toDelete[doc.id] = doc.reference
                }
            }
        }

        // Delete once both searches are done
        val finish = {
            finished += 1
            if (finished == 2) {
                val batch = db.batch()
                for (reference in toDelete.values) {
                    batch.delete(reference)
                }
                batch.commit()
                    .addOnSuccessListener { result(true, null) }
                    .addOnFailureListener { e ->
                        print("Error: $e")
                        result(false, e.message)
                    }
            }
        }

        db.collection(MEMBERSHIPS)
            .whereEqualTo("uid", uid)
            .whereEqualTo("clubId", clubId)
            .get()
            .addOnSuccessListener { snapshot ->
                collect(snapshot)
                finish()
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                finish()
            }

        val prefix = clubId + "_" + uid + "_"
        db.collection(MEMBERSHIPS)
            .orderBy(FieldPath.documentId())
            .startAt(prefix)
            .endAt(prefix + Char(0xF8FF))
            .get()
            .addOnSuccessListener { snapshot ->
                collect(snapshot)
                finish()
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                finish()
            }
    }

    /**
     * Params: uid, clubId, role, result
     *
     * Adds one role for a user in a club. The document only holds clubId, role and uid.
     */
    fun addMembership(uid: String, clubId: String, role: MembershipRole, result: (Boolean, String?) -> Unit) {
        val data = hashMapOf<String, Any>(
            "clubId" to clubId,
            "role" to role.name,
            "uid" to uid
        )
        db.collection(MEMBERSHIPS).document(membershipId(clubId, uid, role))
            .set(data)
            .addOnSuccessListener { result(true, null) }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(false, e.message)
            }
    }

    /**
     * Params: clubIds, result
     *
     * Looks up club names from the clubs collection
     */
    fun getClubNames(clubIds: List<String>, result: (Map<String, String>) -> Unit) {
        if (clubIds.isEmpty()) {
            result(emptyMap())
            return
        }
        db.collection("clubs")
            .whereIn(FieldPath.documentId(), clubIds.take(30))
            .get()
            .addOnSuccessListener { snapshot ->
                val names = mutableMapOf<String, String>()
                for (doc in snapshot.documents) {
                    val name = doc.getString("name")
                    if (name != null) {
                        names[doc.id] = name
                    }
                }
                result(names)
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(emptyMap())
            }
    }

    /**
     * Params: doc (membership document)
     *
     * Turns a membership document into a Membership class, reading from its id what its fields do not say
     */
    private fun toMembership(doc: DocumentSnapshot, knownClubId: String? = null): Membership? {
        return membershipFromDocument(
            documentId = doc.id,
            uidField = doc.getString("uid"),
            clubIdField = doc.getString("clubId"),
            roleField = doc.getString("role"),
            knownClubId = knownClubId,
            positionField = doc.getString("position")
        )
    }
}
