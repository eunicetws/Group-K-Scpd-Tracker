package com.example.myapplication.memberships

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore

enum class MembershipRole { MEMBER, COMMITTEE, ADMIN }

data class Membership(
    val uid: String,
    val clubId: String,
    val role: MembershipRole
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
        for (role in MembershipRole.entries) {
            if (role.name == name) {
                return role
            }
        }
        return null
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
        db.collection(MEMBERSHIPS)
            .whereEqualTo("clubId", clubId)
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
        db.collection(MEMBERSHIPS).document(membershipId(clubId, uid, MembershipRole.MEMBER))
            .delete()
            .addOnSuccessListener { result(true, null) }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(false, e.message)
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
     * Turns a membership document into a Membership class
     */
    private fun toMembership(doc: DocumentSnapshot): Membership? {
        val uid = doc.getString("uid")
        val clubId = doc.getString("clubId")
        val roleName = doc.getString("role")
        if (uid == null || clubId == null || roleName == null) {
            return null
        }
        val role = roleFromName(roleName) ?: return null
        return Membership(uid, clubId, role)
    }
}
