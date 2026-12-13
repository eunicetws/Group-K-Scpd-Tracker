package com.example.myapplication

import android.util.Log
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.myapplication.login.authentication.AuthManager
import com.example.myapplication.login.session.SecureSessionStore
import com.example.myapplication.notifications.PhoneNotifications
import com.example.myapplication.ui.LoggedOutApp
import com.example.myapplication.ui.MainApp
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.login.LoginPage
import com.example.myapplication.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SecureSessionStore.init(applicationContext)
        PhoneNotifications.createChannel(applicationContext)
        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var role by remember { mutableStateOf<Role?>(null) }
                    var clubId by remember { mutableStateOf<String?>(null) }
                    var showLogin by remember { mutableStateOf(false) }
                    // True after switching to Committee, so the committee app opens on the Club tab
                    var openClubTab by remember { mutableStateOf(false) }
                    var checking by remember { mutableStateOf(AuthManager.hasSavedSession()) }

                    LaunchedEffect(Unit) {
                        if (checking) {
                            AuthManager.validateSavedSession { sessionRole ->
                                clubId = AuthManager.currentClubId()
                                role = sessionRole
                                checking = false
                            }
                        }
                    }

                    val loggedInRole = role
                    if (checking) {
                        DelayedLoading(isLoading = true)
                    } else if (loggedInRole != null) {
                        MainApp(
                            role = loggedInRole,
                            clubId = clubId,
                            startOnClubTab = openClubTab,
                            onSignOut = {
                                showLogin = false
                                openClubTab = false
                                clubId = null
                                role = null
                            },
                            onRoleChange = { newRole, newClubId ->
                                Log.d("SwitchClub", "4. App club set to $newClubId")
                                openClubTab = newRole == Role.COMMITTEE
                                clubId = newClubId
                                role = newRole
                            }
                        )
                    } else if (showLogin) {
                        BackHandler { showLogin = false }
                        LoginPage(onLoginSuccess = { pickedRole ->
                            clubId = AuthManager.currentClubId()
                            role = pickedRole
                        })
                    } else {
                        LoggedOutApp(onGoToLogin = { showLogin = true })
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        PhoneNotifications.isAppOpen = true
    }

    override fun onPause() {
        super.onPause()
        PhoneNotifications.isAppOpen = false
    }
}
