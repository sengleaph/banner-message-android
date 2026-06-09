package com.sifu.mycostomnotification

sealed class NetworkQuality {
    object Excellent : NetworkQuality()
    object Good      : NetworkQuality()
    object Fair      : NetworkQuality()
    object Poor      : NetworkQuality()
    object Unknown   : NetworkQuality()
}