package com.example.myapplication

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.myapplication.login.AuthManager
import com.example.myapplication.login.SecureSessionStore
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
        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var role by remember { mutableStateOf<Role?>(null) }
                    var showLogin by remember { mutableStateOf(false) }
                    var checking by remember { mutableStateOf(AuthManager.hasSavedSession()) }

                    LaunchedEffect(Unit) {
                        if (checking) {
                            AuthManager.validateSavedSession { sessionRole ->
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
                            onSignOut = {
                                showLogin = false
                                role = null
                            },
                            onRoleChange = { newRole -> role = newRole }
                        )
                    } else if (showLogin) {
                        BackHandler { showLogin = false }
                        LoginPage(onLoginSuccess = { pickedRole -> role = pickedRole })
                    } else {
                        LoggedOutApp(onGoToLogin = { showLogin = true })
                    }
                }
            }
        }
    }
}