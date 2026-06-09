package com.sifu.mycostomnotification

sealed class NetworkState {
    object Wifi                                    : NetworkState()
    object Ethernet                                : NetworkState()
    object Disconnected                            : NetworkState()
    object Unknown                                 : NetworkState()
    data class  Cellular(
        val type: String,
        val quality: NetworkQuality = NetworkQuality.Unknown
    ) : NetworkState()
}