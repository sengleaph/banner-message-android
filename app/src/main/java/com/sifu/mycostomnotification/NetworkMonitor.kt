package com.sifu.mycostomnotification

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class NetworkMonitor(private val context: Context) {

    private val _networkState = MutableStateFlow<NetworkState>(NetworkState.Unknown)
    val networkState: StateFlow<NetworkState> = _networkState.asStateFlow()

    private val _shouldPromptNetworkSwitch = MutableStateFlow(false)
    val shouldPromptNetworkSwitch: StateFlow<Boolean> = _shouldPromptNetworkSwitch.asStateFlow()

    private var weakSignalCount = 0
    private val weakSignalThreshold = 3

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val callback = object : ConnectivityManager.NetworkCallback() {

        override fun onAvailable(network: Network) {
            val caps = connectivityManager.getNetworkCapabilities(network)
            if (caps != null) {
                updateState(caps)
            }
        }

        override fun onLost(network: Network) {
            weakSignalCount = 0 // ✅ Fix 1: reset counter on network loss
            _networkState.value = NetworkState.Disconnected
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities,
        ) {
            updateState(networkCapabilities)
        }
    }

    private fun updateState(caps: NetworkCapabilities) {
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
            !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        ) {
            _networkState.value = NetworkState.Disconnected
            return
        }

        when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                weakSignalCount = 0
                _networkState.value = NetworkState.Wifi
            }

            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                val rawType   = getMobileNetworkType()
                val signalDbm = getSignalStrength(caps)
                val quality   = evaluateQuality(rawType, signalDbm)

                if (rawType == "5G" && quality == NetworkQuality.Good) {
                    weakSignalCount++
                    if (weakSignalCount >= weakSignalThreshold) {
                        weakSignalCount = 0
                        forceDowngradeTo4G()
                    }
                } else {
                    weakSignalCount = 0
                }

                _networkState.value = NetworkState.Cellular(
                    type    = rawType,
                    quality = quality
                )
            }

            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> {
                weakSignalCount = 0
                _networkState.value = NetworkState.Ethernet
            }

            else -> _networkState.value = NetworkState.Unknown
        }
    }

    private fun getSignalStrength(caps: NetworkCapabilities): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            caps.signalStrength
        } else {
            Int.MIN_VALUE
        }
    }

    private fun getMobileNetworkType(): String {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) return "Mobile"

        return try {
            val telephonyManager =
                context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            when (telephonyManager.dataNetworkType) {
                TelephonyManager.NETWORK_TYPE_NR    -> "5G"
                TelephonyManager.NETWORK_TYPE_LTE   -> "4G" // ✅ Fix 2: keep consistent
                TelephonyManager.NETWORK_TYPE_HSPAP -> "3G"
                TelephonyManager.NETWORK_TYPE_HSPA  -> "3G"
                TelephonyManager.NETWORK_TYPE_UMTS  -> "3G"
                TelephonyManager.NETWORK_TYPE_EDGE  -> "2G"
                TelephonyManager.NETWORK_TYPE_GPRS  -> "2G"
                else                                -> "Mobile"
            }
        } catch (e: SecurityException) {
            "Mobile"
        }
    }

    private fun evaluateQuality(type: String, signalDbm: Int): NetworkQuality {
        return when (type) {
            "5G" -> when {
                signalDbm == Int.MIN_VALUE -> NetworkQuality.Excellent
                signalDbm >= -80           -> NetworkQuality.Excellent
                signalDbm >= -95           -> NetworkQuality.Good
                else                       -> NetworkQuality.Poor
            }
            "4G" -> when { // ✅ Fix 2: was "4G LTE" — must match getMobileNetworkType()
                signalDbm == Int.MIN_VALUE -> NetworkQuality.Good
                signalDbm >= -85           -> NetworkQuality.Good
                signalDbm >= -100          -> NetworkQuality.Fair
                else                       -> NetworkQuality.Poor
            }
            "3G" -> NetworkQuality.Fair
            "2G" -> NetworkQuality.Poor
            else  -> NetworkQuality.Poor
        }
    }

    // ✅ Fix 3: removed setPreferredNetworkTypeBitmask — hidden @hide API
    // not in public SDK — always unresolved for normal apps
    // replaced with _shouldPromptNetworkSwitch flag
    private fun forceDowngradeTo4G() {
        _shouldPromptNetworkSwitch.value = true
    }

    // ✅ Fix 4: added dismissNetworkSwitchPrompt()
    // was missing — without it the dialog could never be dismissed
    fun dismissNetworkSwitchPrompt() {
        _shouldPromptNetworkSwitch.value = false
    }

    fun start() {
        connectivityManager.registerDefaultNetworkCallback(callback)
    }

    fun stop() {
        weakSignalCount = 0 // ✅ Fix 1: also reset on stop
        connectivityManager.unregisterNetworkCallback(callback)
    }
}