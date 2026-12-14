package com.example.myapplication.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myapplication.Role
import com.example.myapplication.events.AdminEventManager
import com.example.myapplication.login.authentication.AuthManager
import com.example.myapplication.login.rememberIsOnline
import com.example.myapplication.login.session.SecureSessionStore
import com.example.myapplication.ui.MainApp
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Gives admins the approval pages and everyone else the normal app, without changing the backend session roles.
 *
 * Only an account already known to be an admin on this phone waits for the server. Everyone else goes straight to the
 * app, so a slow or unreachable server never locks a student out; if the check then says they are an admin, the
 * approval pages replace the app. (App register the phone, but user cannot use another phone 24 hour after logout, tell the user when they sign in to the phone the first time)
 *
 * @param role The role the user is acting as.
 * @param clubId The committee club, or null.
 * @param startOnClubTab True to open the committee app on the Club tab.
 * @param onSignOut Called after signing out.
 * @param onRoleChange Called with the new role and club after View As switched them.
 */
@Composable
fun RoleAwareApp(
    role: Role,
    clubId: String?,
    startOnClubTab: Boolean,
    onSignOut: () -> Unit,
    onRoleChange: (Role, String?) -> Unit
) {
    val uid = AuthManager.currentUserId()
    val online = rememberIsOnline()
    var admin by remember(uid) { mutableStateOf(SecureSessionStore.wasAdmin(uid)) }
    var verified by remember(uid) { mutableStateOf(false) }
    var error by remember(uid) { mutableStateOf<String?>(null) }
    var retry by remember(uid) { mutableIntStateOf(0) }
    LaunchedEffect(uid, online, retry) {
        error = null
        if (online) {
            val (allowed, failure) = suspendCancellableCoroutine<Pair<Boolean, String?>> { continuation ->
                AdminEventManager.isAdmin { allowed, failure ->
                    if (continuation.isActive) continuation.resume(allowed to failure)
                }
            }
            if (failure == null) {
                admin = allowed
                verified = true
                SecureSessionStore.saveAdminHint(if (allowed) uid else null)
            } else {
                error = failure
            }
        }
    }
    val signOut: () -> Unit = { AuthManager.logOut(); onSignOut() }
    when {
        !admin -> MainApp(role, clubId, startOnClubTab, onSignOut, onRoleChange)
        // A new ViewModel for each account, so one admin never sees another's approval state
        verified && online -> AdminApprovalScreen(onSignOut = signOut, vm = remember(uid) { AdminApprovalViewModel() })
        online && error == null -> Box(Modifier.fillMaxSize().systemBarsPadding()) { CircularProgressIndicator() }
        else -> Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Cannot verify access", style = MaterialTheme.typography.headlineSmall)
            Text(error ?: "Connect to the internet to manage event requests.")
            Button(onClick = { retry++ }, enabled = online) { Text("Retry") }
            OutlinedButton(onClick = signOut) { Text("Sign out") }
        }
    }
}
