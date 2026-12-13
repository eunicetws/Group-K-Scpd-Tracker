package com.example.myapplication.login.authentication

import android.content.Context
import android.util.Log
import com.example.myapplication.Role
import com.example.myapplication.clubs.MembershipManager
import com.example.myapplication.clubs.MembershipRole
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.example.myapplication.attendance.LocalStore
import com.example.myapplication.login.session.SecureSessionStore
import com.example.myapplication.login.session.SessionApi
import com.example.myapplication.login.session.properties.AccessToken
import com.example.myapplication.login.session.properties.SessionCheck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Logging in and out, accounts and the saved session, with Firebase Authentication, Firestore and the session cloud
 * functions (see SessionApi). The checks and messages that need no Firebase are in LoginRules.
 *
 * After a login the server makes a session. Only its id is kept on the phone (see SecureSessionStore), together
 * with the role and the club the session is for.
 */
object AuthManager {

    private val auth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    /** The user signed in to Firebase now, or null if nobody is. */
    val currentUser: FirebaseUser?
        get() = auth.currentUser

    /**
     * Gets the id of the user signed in to Firebase.
     *
     * @return The user's id, or null when nobody is logged in.
     */
    fun currentUserId(): String? {
        return auth.currentUser?.uid
    }

    /**
     * Makes a new account for the person using the app, and saves their details. If the details cannot be saved the
     * account is deleted again, so there is never an account without details.
     *
     * @param email The email of the new account.
     * @param password The password of the new account.
     * @param name The name of the person.
     * @param result Called with true and the new user's id, or false and the message to show.
     */
    fun signUp(email: String, password: String, name: String, result: (Boolean, String?) -> Unit) {

        val nameError = LoginRules.nameError(name)
        if (nameError != null) {
            result(false, nameError)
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

    /**
     * Makes another person's account while the admin stays logged in. It signs in a second Firebase app named
     * NFirebase to make the account, so the admin's own login is not replaced. If the details cannot be saved the
     * new account is deleted again.
     *
     * @param context Used to start the second Firebase app the first time.
     * @param email The email of the new account.
     * @param password The password of the new account.
     * @param name The name of the person.
     * @param clubId The club the person is on the committee of, or null for none.
     * @param clubIdMember The clubs the person is a member of.
     * @param school The school code, or null for none.
     * @param course The course id, or null for none.
     * @param year The year of study, or null for none.
     * @param libNum The library number, or null for none.
     * @param result Called with true and the new user's id, or false and the message to show.
     */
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
        val nameError = LoginRules.nameError(name)
        if (nameError != null) {
            result(false, nameError)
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

    /** The access token in use, kept in memory only. Null when there is none, or after a role switch or log out. */
    private var accessToken: AccessToken? = null

    /**
     * Checks whether the phone holds a session from an earlier login. The server has not been asked yet, see
     * validateSavedSession.
     *
     * @return True if somebody is signed in to Firebase and a session id is saved.
     */
    fun hasSavedSession(): Boolean {
        return auth.currentUser != null && SecureSessionStore.load() != null
    }

    /**
     * Asks the server whether the saved session is still valid. A session the server refuses logs the user out.
     * If the server cannot be reached the user stays logged in. A rotated session id, the role and the club the
     * server gives are saved on the phone.
     *
     * @param onResult Called with the role to open the app as, or null if the user has to log in again.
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
                // A switch made without signal is newer than the server's session, it is sent by MainApp
                if (serverRole != null && !SecureSessionStore.isRoleWaiting()) {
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

    /**
     * Switches between student and committee, or between two clubs. The server makes a new session, the new one is
     * saved on the phone and the old one is ended.
     *
     * @param newRole The role to switch to.
     * @param clubId The club to switch to for a committee session, or null for a student session.
     * @param onResult Called with true and null, or false and the message to show.
     */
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
                SecureSessionStore.saveRoleWaiting(false)
                accessToken = null
                if (oldSessionId != null) {
                    SessionApi.revoke(oldSessionId) {}
                }
                onResult(true, null)
            }
        }
    }

    /**
     * Switches role or club without signal. It only changes what the app shows: the server checks committee
     * membership itself on every request, and is told about the switch once the phone is online.
     *
     * @param newRole The role to switch to.
     * @param clubId The committee club, or null for a student.
     */
    fun switchRoleOffline(newRole: Role, clubId: String?) {
        SecureSessionStore.saveRole(newRole)
        SecureSessionStore.saveClubId(clubId)
        SecureSessionStore.saveRoleWaiting(true)
    }

    /**
     * Checks whether a role switch made without signal is still to be sent to the server.
     *
     * @return True if it is.
     */
    fun isRoleSwitchWaiting(): Boolean {
        return SecureSessionStore.isRoleWaiting()
    }

    /**
     * Gets a short-lived access token for the server. The token already held is used until it has less than a
     * minute left. Nothing uses it yet.
     *
     * @param onResult Called with the token, or null if there is no saved session or the token could not be obtained.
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

    /**
     * Gets the club the saved session is for.
     *
     * @return The club id, or null for a student session or when nothing is saved.
     */
    fun currentClubId(): String? {
        return SecureSessionStore.loadClubId()
    }

    /**
     * Logs in with Firebase, then asks the server for a session and saves its id. If the server refuses the session,
     * for example a committee login for a club that is not active, the user is signed out again.
     *
     * @param role The role to log in as.
     * @param email The email that was typed.
     * @param password The password that was typed.
     * @param onResult Called with true and null, or false and the message to show.
     */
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
            .addOnFailureListener { result(false, LoginRules.WRONG_CREDENTIALS) }
    }

    /**
     * Logs out: forgets the saved session on the phone and ends it on the server. Firebase is signed out once the
     * server has answered, but only if the same user is still signed in then (see LoginRules.shouldSignOut).
     */
    fun logOut() {
        val sessionId = SecureSessionStore.load()
        val uid = auth.currentUser?.uid
        SecureSessionStore.clear()
        LocalStore.clearForLogout()
        accessToken = null
        if (sessionId == null) {
            auth.signOut()
            return
        }
        // User sign out, end this session. In case it comes late, only remove access to the user who signed out
        SessionApi.revoke(sessionId) {
            if (LoginRules.shouldSignOut(auth.currentUser?.uid, uid)) {
                auth.signOut()
            }
        }
    }

    /**
     * Reads one user's saved details from the users collection, for the Profile page.
     *
     * @param uid The id of the user.
     * @param result Called with the user's details and null, or null and the message to show.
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

    /**
     * Loads the active clubs, for the admin's list of clubs when making an account.
     *
     * @param result Called with each club's id and name sorted by name and null, or an empty list and the message
     * to show.
     */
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

    /**
     * Saves a new user's details in the users collection, then their club memberships.
     *
     * @param db The Firestore to save to, the admin's or the second Firebase app's.
     * @param uid The id of the new user.
     * @param name The name of the person.
     * @param email The email of the account.
     * @param clubId The club the person is on the committee of, or null for none.
     * @param clubIdMember The clubs the person is a member of.
     * @param school The school code, or null for none.
     * @param course The course id, or null for none.
     * @param year The year of study, or null for none.
     * @param libNum The library number, or null for none.
     * @param scpdPoints The points to start with.
     * @param totalEvents The number of events to start with.
     * @param onDone Called with true and null, or false and the message to show.
     */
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
     * @param uid The id of the user.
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
