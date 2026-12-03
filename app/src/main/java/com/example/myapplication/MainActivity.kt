package com.example.myapplication

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.myapplication.login.AuthManager
import com.example.myapplication.login.SecureSessionStore
import com.example.myapplication.ui.MainApp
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
                    // Skip the login screen if a session exists
                    var isLoggedIn by remember { mutableStateOf(AuthManager.hasSavedSession()) }
                    // True while the server is confirming the saved session
                    var checking by remember { mutableStateOf(isLoggedIn) }

                    LaunchedEffect(Unit) {
                        if (checking) {
                            AuthManager.validateSavedSession { ok ->
                                isLoggedIn = ok
                                checking = false
                            }
                        }
                    }

                    if (checking) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else if (isLoggedIn) {
                        MainApp(onSignOut = { isLoggedIn = false })
                    } else {
                        LoginPage(
                            onLoginSuccess = { role ->
                                isLoggedIn = true
                            }
                        )
                    }
                }
            }
        }
    }
}