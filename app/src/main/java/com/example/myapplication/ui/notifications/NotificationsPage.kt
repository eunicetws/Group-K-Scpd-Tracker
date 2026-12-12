package com.example.myapplication.ui.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.login.authentication.AuthManager
import com.example.myapplication.notifications.AppNotificationManager
import com.example.myapplication.notifications.properties.AppNotification
import com.example.myapplication.notifications.properties.NotificationRules
import com.example.myapplication.ui.components.DelayedLoading
import com.example.myapplication.ui.components.HeaderBack
import com.example.myapplication.ui.theme.BodyStyle
import com.example.myapplication.ui.theme.HintStyle
import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.ui.theme.Navy
import com.example.myapplication.ui.theme.PageTitleStyle
import com.example.myapplication.ui.theme.SmallTitleStyle
import com.example.myapplication.ui.theme.White
import java.util.Date

/**
 * The list opened by the bell: each notification with its time, in the order given.
 *
 * @param notifications The notifications to show, newest first.
 * @param modifier Layout changes from the caller.
 * @param onBack Called when Back is tapped.
 */
@Composable
fun NotificationsPage(notifications: List<AppNotification>, modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(White)
    ) {
        HeaderBack(onBackClick = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Notification", style = PageTitleStyle)
            Spacer(Modifier.height(12.dp))

            if (notifications.isEmpty()) {
                Text("No notifications yet", style = HintStyle)
            }

            // One line per notification, with a navy line above each
            for ((_, notification1, time) in notifications) {
                HorizontalDivider(thickness = 1.5.dp, color = Navy)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(notification1, style = SmallTitleStyle, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    Text(NotificationRules.timeText(time), style = BodyStyle)
                }
            }
        }
    }
}

/**
 * Loads the user's notifications from Firestore and shows them on the Notification page, with the loading screen
 * until they have loaded. Back, on the page or the phone's, calls onBack.
 *
 * @param modifier Layout changes from the caller.
 * @param onBack Called when Back is tapped.
 */
@Composable
fun NotificationsPageFirebase(modifier: Modifier = Modifier, onBack: () -> Unit = {}) {
    val inPreviewPane = LocalInspectionMode.current
    var notifications by remember { mutableStateOf<List<AppNotification>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    BackHandler { onBack() }

    LaunchedEffect(Unit) {
        val user = AuthManager.currentUser
        if (inPreviewPane || user == null) {
            loading = false
            return@LaunchedEffect
        }
        AppNotificationManager.getNotifications(user.uid) { loaded ->
            notifications = loaded
            loading = false
        }
    }

    Box(modifier.fillMaxSize()) {
        NotificationsPage(notifications = notifications, onBack = onBack)
        DelayedLoading(isLoading = loading)
    }
}

/** The Notification page with a reminder, an error and an older reminder, in the preview pane. */
@Preview(name = "Notifications", showBackground = true, heightDp = 800)
@Composable
fun NotificationsPagePreview() {
    val hour = 60 * 60 * 1000L
    val now = System.currentTimeMillis()
    MyApplicationTheme {
        NotificationsPage(
            notifications = listOf(
                AppNotification("1", "Music Festival starts now", Date(now)),
                AppNotification("2", "Error: Failed attendance for Cancer Conspiracy Theory", Date(now - hour)),
                AppNotification("3", "Cancer Conspiracy Theory starts in 30 min", Date(now - 2 * hour))
            )
        )
    }
}
