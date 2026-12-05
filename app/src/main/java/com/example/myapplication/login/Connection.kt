package com.example.myapplication.login

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/**
 * Params: manager (Android's ConnectivityManager)
 *
 * Returns true if the phone's current network can reach the internet, false if there is no network.
 */
fun isOnline(manager: ConnectivityManager): Boolean {
    val network = manager.activeNetwork
    if (network == null) {
        return false
    }
    val capabilities = manager.getNetworkCapabilities(network)
    if (capabilities == null) {
        return false
    }
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/**
 * Params: none
 *
 * Returns whether the phone is online, and updates the screen straight away when the internet goes off or comes back.
 * Always true in the preview pane.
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

    return online
}
