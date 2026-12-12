package com.example.myapplication.login

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds


// How often the network is checked again, 1 second (1000 milliseconds).
// Short enough that the pages come back almost as soon as the phone is online,
// and checking only asks Android about the network (no internet is used), so doing it every second costs almost nothing
private const val CHECK_EVERY_MILLIS = 1000L

/**
 * Checks whether the phone's current network can reach the internet.
 *
 * @param manager Android's ConnectivityManager.
 * @return True if the current network can reach the internet, false if there is no network.
 */
fun isOnline(manager: ConnectivityManager): Boolean {
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/**
 * Keeps track of whether the phone is online, and updates the screen straight away when the internet goes off or
 * comes back. It is always true in the preview pane.
 *
 * @return True while the phone is online.
 */
@Composable
fun rememberIsOnline(): Boolean {
    // Previews have no network, so treat them as online
    if (LocalInspectionMode.current) {
        return true
    }

    // Check the network once when the screen opens
    val context = LocalContext.current
    val manager = remember { context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager }
    var online by remember { mutableStateOf(isOnline(manager)) }

    // Listen for the network changing, and stop listening when the screen closes
    DisposableEffect(manager) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                online = isOnline(manager)
            }

            override fun onLost(network: Network) {
                online = isOnline(manager)
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                online = isOnline(manager)
            }
        }
        manager.registerDefaultNetworkCallback(callback)
        onDispose {
            manager.unregisterNetworkCallback(callback)
        }
    }

    // Also check again every 1 second while the screen is open
    LaunchedEffect(manager) {
        while (true) {
            online = isOnline(manager)
            delay(CHECK_EVERY_MILLIS.milliseconds)
        }
    }

    return online
}
