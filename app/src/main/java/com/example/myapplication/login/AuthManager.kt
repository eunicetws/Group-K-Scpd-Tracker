package com.example.myapplication.login

import android.content.Context
import android.util.Log
import com.example.myapplication.Role
import com.example.myapplication.clubs.MembershipManager
import com.example.myapplication.clubs.MembershipRole
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object AuthManager {

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    /**
     * Params: none
     *
     * The id of the logged in user, or null when nobody is logged in.
     * Pages use this so they do not need Firebase themselves.
     */
    fun currentUserId(): String? {
        return auth.currentUser?.uid
    }

    fun signUp(email: String, password: String, name: String, result: (Boolean, String?) -> Unit) {

        if (name.isBlank()) {
            result(false, "Name is required")
            return
        }

        auth.createUserWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { authResult ->
                val user = authResult.user
                if (user == null) {
                    result(false, "Unknown error")
                    return@addOnSuccessListener
                }
                saveUser(
                    db = FirebaseFirestore.getInstance(),
                    uid = user.uid,
                    name = name,
                    email = email,
                    scpdPoints = 0,
                    totalEvents = 0
                ) { pass, error ->
                    if (pass) {
                        user.sendEmailVerification()
                        result(true, user.uid)
                    } else {
                        // Delete the account if any issue uploading to firebase occur
                        user.delete()
                        result(false, error)
                    }
                }
            }
            .addOnFailureListener { e -> result(false, e.message) }
    }

    // Create another account when logged in (admin)
    fun createUser(
        context: Context,
        email: String,
        password: String,
        name: String,
        clubId: String? = null,
        clubIdMember: List<String> = emptyList(),
        school: String? = null,
        course: String? = null,
        year: Int? = null,
        libNum: Int? = null,
        position: String = "",
        result: (Boolean, String?) -> Unit
    ) {
        if (name.isBlank()) {
            result(false, "Name is required")
            return
        }

        val firebase = try {
            FirebaseApp.getInstance("NFirebase")
        } catch (_: IllegalStateException) {
            FirebaseApp.initializeApp(context, FirebaseApp.getInstance().options, "NFirebase")
        }
        val nFirebase = FirebaseAuth.getInstance(firebase)

        nFirebase.createUserWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { authResult ->
                val newUser = authResult.user
                if (newUser == null) {
                    result(false, "Unknown error")
                    return@addOnSuccessListener
                }
                saveUser(
                    db = FirebaseFirestore.getInstance(firebase),
                    uid = newUser.uid,
                    name = name,
                    email = email,
                    clubId = clubId,
                    clubIdMember = clubIdMember,
                    school = school,
                    course = course,
                    year = year,
                    libNum = libNum,
                    position = position,
                    scpdPoints = 0,
                    totalEvents = 0
                ) { ok, error ->
                    if (ok) {
                        nFirebase.signOut()   // admin is still logged in
                        result(true, newUser.uid)
                    } else {
                        // If name isn't saved account deleted
                        newUser.delete().addOnCompleteListener {
                            nFirebase.signOut()
                            result(false, error)
                        }
                    }
                }
            }
            .addOnFailureListener { e -> result(false, e.message) }
    }

    private var accessToken: AccessToken? = null

    /** check for saved session */
    fun hasSavedSession(): Boolean {
        return auth.currentUser != null && SecureSessionStore.load() != null
    }

    /**
     * Asks the server whether the saved session is still valid
     * Also save the role the user was on when it
     */
    fun validateSavedSession(onResult: (Role?) -> Unit) {
        val sessionId = SecureSessionStore.load()
        if (auth.currentUser == null || sessionId == null) {
            logOut()
            onResult(null)
            return
        }
        SessionApi.validate(sessionId) { validated ->
            if (validated.check == SessionCheck.INVALID) {
                logOut()
                onResult(null)
            } else {
                val rotatedSessionId = validated.newSessionId
                if (rotatedSessionId != null) {
                    SecureSessionStore.save(rotatedSessionId)
                }
                val serverRole = validated.role
                if (serverRole != null) {
                    SecureSessionStore.saveRole(serverRole)
                    SecureSessionStore.saveClubId(validated.clubId)
                }
                var role = SecureSessionStore.loadRole()
                if (role == null) {
                    role = Role.STUDENT
                }
                onResult(role)
            }
        }
    }

    /**Switch from student to committee or vice versa*/
    fun switchRole(newRole: Role, clubId: String?, onResult: (Boolean, String?) -> Unit) {
        val oldSessionId = SecureSessionStore.load()
        SessionApi.create(newRole, clubId) { sessionId, sessionClubId, error ->
            Log.d("SwitchClub", "2. Asked for $clubId, server gave $sessionClubId, error $error")
            if (sessionId == null) {
                onResult(false, error)
            } else {
                SecureSessionStore.save(sessionId)
                SecureSessionStore.saveRole(newRole)
                SecureSessionStore.saveClubId(sessionClubId)
                accessToken = null
                if (oldSessionId != null) {
                    SessionApi.revoke(oldSessionId) {}
                }
                onResult(true, null)
            }
        }
    }

    /**
     * Gives a shorter access token.
     * Currently not in used
     */
    fun getAccessToken(onResult: (String?) -> Unit) {
        val cached = accessToken
        if (cached != null && cached.expiresAtMillis - System.currentTimeMillis() > 60_000) {
            onResult(cached.token)
            return
        }
        val sessionId = SecureSessionStore.load()
        if (sessionId == null) {
            onResult(null)
            return
        }
        SessionApi.getAccessToken(sessionId) { token ->
            accessToken = token
            if (token == null) {
                onResult(null)
            } else {
                onResult(token.token)
            }
        }
    }

    fun currentClubId(): String? {
        return SecureSessionStore.loadClubId()
    }

    fun logIn(role: Role, email: String, password: String, onResult: (Boolean, String?) -> Unit) {

        // Once Firebase accepts the login, ask the server for a session and keep only its id.
        // If the server refuses, the login fails.
        val result: (Boolean, String?) -> Unit = { success, info ->
            if (!success) {
                onResult(false, info)
            } else {
                SessionApi.create(role, null) { sessionId, sessionClubId, error ->
                    if (sessionId == null) {
                        auth.signOut()
                        onResult(false, error)
                    } else {
                        SecureSessionStore.save(sessionId)
                        SecureSessionStore.saveRole(role)
                        SecureSessionStore.saveClubId(sessionClubId)
                        onResult(true, info)
                    }
                }
            }
        }

        auth.signInWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener {
                // The server checks committee membership when it makes the session
                result(true, null)
            }
            .addOnFailureListener { result(false, "Incorrect Email or Password") }
    }

    fun logOut() {
        val sessionId = SecureSessionStore.load()
        val uid = auth.currentUser?.uid
        SecureSessionStore.clear()
        accessToken = null
        if (sessionId == null) {
            auth.signOut()
            return
        }
        // User sign out, end this session. In case it comes late, only remove access to the user who signed out
        SessionApi.revoke(sessionId) {
            if (shouldSignOut(auth.currentUser?.uid, uid)) {
                auth.signOut()
            }
        }
    }

    fun shouldSignOut(currentUid: String?, uidAtLogOut: String?): Boolean {
        return currentUid != null && currentUid == uidAtLogOut
    }

    /**
     * Params: uid, result (the user's details, or null and the error message)
     *
     * Reads one user's saved details from the users collection, for the profile page.
     */
    fun getUserDetails(uid: String, result: (UserDetails?, String?) -> Unit) {
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                var studentId: String? = null
                if (doc.get("student_id") != null) {
                    studentId = doc.get("student_id").toString()
                }
                var libraryNumber: String? = null
                if (doc.get("libNum") != null) {
                    libraryNumber = doc.get("libNum").toString()
                }
                var scpdPoints: Long = 0
                val pointsValue = doc.getLong("scpd_points")
                if (pointsValue != null) {
                    scpdPoints = pointsValue
                }
                var totalEvents: Long = 0
                val eventsValue = doc.getLong("total_events")
                if (eventsValue != null) {
                    totalEvents = eventsValue
                }
                val details = UserDetails(
                    name = doc.getString("name"),
                    studentId = studentId,
                    libraryNumber = libraryNumber,
                    year = doc.getLong("year"),
                    scpdPoints = scpdPoints,
                    totalEvents = totalEvents,
                    courseId = doc.getString("course"),
                    schoolId = doc.getString("school")
                )
                result(details, null)
            }
            .addOnFailureListener { e ->
                print("Error: $e")
                result(null, e.message)
            }
    }

    fun getClubs(result: (List<Pair<String, String>>, String?) -> Unit) {
        FirebaseFirestore.getInstance()
            .collection("clubs")
            .whereEqualTo("isActive", true)
            .get()
            .addOnSuccessListener { snapshot ->
                val clubs = mutableListOf<Pair<String, String>>()
                for (doc in snapshot.documents) {
                    val clubName = doc.getString("name")
                    if (clubName != null) {
                        clubs.add(Pair(doc.id, clubName))
                    }
                }
                clubs.sortBy { club -> club.second }
                result(clubs, null)
            }
            .addOnFailureListener { e -> result(emptyList(), e.message) }
    }

    private fun saveUser(
        db: FirebaseFirestore,
        uid: String,
        name: String,
        email: String,
        clubId: String? = null,
        clubIdMember: List<String> = emptyList(),
        school: String? = null,
        course: String? = null,
        year: Int? = null,
        libNum: Int? = null,
        position: String = "",
        scpdPoints: Int,
        totalEvents: Int,
        onDone: (Boolean, String?) -> Unit
    ) {
        val data = HashMap<String, Any>()
        data["name"] = name.trim()
        data["email"] = email.trim()
        if (!school.isNullOrBlank()) {
            data["school"] = school       // school code, e.g. MCOMP
        }
        if (!course.isNullOrBlank()) {   // course id, e.g. MCOMP002
            data["course"] = course.trim()
        }
        if (year != null) {
            data["year"] = year
        }
        if (libNum != null) {
            data["libNum"] = libNum      // library number, e.g. 116372189
        }
        data["scpd_points"] = scpdPoints
        data["total_events"] = totalEvents

        // Save the user, then their club memberships
        val memberships = mutableListOf<Pair<String, MembershipRole>>()
        for (memberClubId in clubIdMember) {
            memberships.add(Pair(memberClubId, MembershipRole.MEMBER))
        }
        if (!clubId.isNullOrBlank()) {
            memberships.add(Pair(clubId, MembershipRole.COMMITTEE))
        }
        db.collection("users").document(uid)
            .set(data)
            .addOnSuccessListener {
                CoroutineScope(Dispatchers.Main).launch {
                    try {
                        // The position is only a label. Who is president is isPresident in Firebase
                        addMemberships(uid, memberships, position)
                        onDone(true, null)
                    } catch (e: Exception) {
                        print("Error: $e")
                        onDone(false, e.message)
                    }
                }
            }
            .addOnFailureListener { e -> onDone(false, e.message) }
    }

    /**
     * Saves a new user's club memberships one at a time.
     *
     * @param uid Id of the user.
     * @param memberships Each club id and the role in it.
     * @param position Saved on the committee membership, for example Treasurer.
     * @throws Exception If a save fails.
     */
    private suspend fun addMemberships(uid: String, memberships: List<Pair<String, MembershipRole>>, position: String) {
        for ((clubId, role) in memberships) {
            var rolePosition = ""
            if (role == MembershipRole.COMMITTEE) {
                rolePosition = position
            }
            MembershipManager.addMembership(uid, clubId, role, rolePosition)
        }
    }
}
