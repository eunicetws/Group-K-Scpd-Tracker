package com.example.myapplication.ui.attendance

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import com.example.myapplication.ui.theme.MyApplicationTheme

// Temporary host for running the projector screen on the emulator with a fake event.
// The real version will take the event and its secret from Firestore.
class ProjectorTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MyApplicationTheme {
                ProjectorScreen(
                    eventId = "demo-event",
                    eventTitle = "Chess Night (demo)",
                    secret = DEMO_SECRET,
                    modifier = Modifier.safeDrawingPadding()
                )
            }
        }
    }

    companion object {
        // Demo only. Real secrets are random per event.
        private const val DEMO_SECRET = "demo-secret-not-for-production"
    }
}