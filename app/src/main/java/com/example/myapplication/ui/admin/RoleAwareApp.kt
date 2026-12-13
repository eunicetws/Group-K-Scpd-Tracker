package com.example.myapplication.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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

/** Routes a verified admin to the real approval UI without changing the backend session roles. */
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
    var checking by remember(uid) { mutableStateOf(online) }
    var error by remember(uid) { mutableStateOf<String?>(null) }
    var retry by remember(uid) { mutableIntStateOf(0) }
    LaunchedEffect(uid, online, retry) {
        checking = online
        error = null
        if (online) {
            val (allowed, failure) = suspendCancellableCoroutine<Pair<Boolean, String?>> { continuation ->
                AdminEventManager.isAdmin { allowed, failure ->
                    if (continuation.isActive) continuation.resume(allowed to failure)
                }
            }
            if (failure == null) {
                admin = allowed
                SecureSessionStore.saveAdminHint(if (allowed) uid else null)
            } else {
                error = failure
            }
        }
        checking = false
    }
    val signOut: () -> Unit = { AuthManager.logOut(); onSignOut() }
    when {
        checking -> Box(Modifier.fillMaxSize().systemBarsPadding()) { CircularProgressIndicator() }
        error != null || (admin && !online) -> Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Cannot verify access", style = MaterialTheme.typography.headlineSmall)
            Text(error ?: "Connect to the internet to manage event requests.")
            Button(onClick = { retry++ }, enabled = online) { Text("Retry") }
            OutlinedButton(onClick = signOut) { Text("Sign out") }
        }
        admin -> AdminDashboard(onSignOut = signOut)
        else -> MainApp(role, clubId, startOnClubTab, onSignOut, onRoleChange)
    }
}

@Composable
private fun AdminDashboard(onSignOut: () -> Unit) {
    var reviewing by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = reviewing) { reviewing = false }
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("s-CPD Admin", style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = onSignOut) { Text("Sign out") }
        }
        if (reviewing) {
            TextButton(onClick = { reviewing = false }) { Text("Back to dashboard") }
            // New real ViewModel for each visit; never reuse a previous account's approval state.
            val vm = remember { AdminApprovalViewModel() }
            Box(Modifier.weight(1f)) { AdminApprovalScreen(vm = vm) }
        } else {
            Spacer(Modifier.height(20.dp))
            Text("Event management", style = MaterialTheme.typography.titleLarge)
            Text("Review club requests and approve or reject pending events.")
            Spacer(Modifier.height(16.dp))
            Button(onClick = { reviewing = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Review event requests")
            }
        }
    }
}