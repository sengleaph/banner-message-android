package com.sifu.mycostomnotification

import android.R.attr.translationY
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SignalCellular0Bar
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.SignalCellularAlt2Bar
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.sifu.mycostomnotification.ui.theme.MyCostomNotificationTheme
import io.github.fletchmckee.liquid.LiquidState
import io.github.fletchmckee.liquid.liquefiable
import io.github.fletchmckee.liquid.liquid
import io.github.fletchmckee.liquid.rememberLiquidState
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var networkMonitor: NetworkMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        networkMonitor = NetworkMonitor(this)

        setContent {
            MyCostomNotificationTheme {

                val networkState by networkMonitor.networkState.collectAsState()
                val liquidState = rememberLiquidState()
                val shouldPrompt         by networkMonitor.shouldPromptNetworkSwitch.collectAsState()
                if (shouldPrompt) {
                    AlertDialog(
                        onDismissRequest = {
                            networkMonitor.dismissNetworkSwitchPrompt()
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.SignalCellular0Bar,
                                contentDescription = null
                            )
                        },
                        title = {
                            Text("Unstable 5G Detected")
                        },
                        text = {
                            Text("Your 5G signal is weak. Switch to 4G LTE for a more stable connection.")
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    networkMonitor.dismissNetworkSwitchPrompt()
                                    // ✅ open mobile network settings
                                    // user can manually select preferred network type
//                                    startActivity(
//                                        Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS)
//                                            .apply {
//                                                // fallback if ACTION_NETWORK_OPERATOR_SETTINGS
//                                                // is not available on some devices
//                                                if (resolveActivity(packageManager) == null) {
//                                                    action = Settings.ACTION_WIRELESS_SETTINGS
//                                                }
//                                            }
//                                    )
                                }
                            ) {
                                Text("Open Settings")
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    networkMonitor.dismissNetworkSwitchPrompt()
                                }
                            ) {
                                Text("Dismiss")
                            }
                        }
                    )
                }

                val bannerInfo = when (val state = networkState) {
                    is NetworkState.Wifi -> BannerInfo(
                        icon    = Icons.Default.Wifi,
                        message = "Connected via Wi-Fi",
                        show    = true
                    )
                    is NetworkState.Cellular -> when (state.quality) {
                        NetworkQuality.Excellent -> BannerInfo(
                            icon    = Icons.Default.SignalCellularAlt,
                            message = "Connected via ${state.type}",
                            show    = true
                        )
                        NetworkQuality.Good -> BannerInfo(
                            icon    = Icons.Default.SignalCellularAlt,
                            message = "Connected via ${state.type}",
                            show    = true
                        )
                        NetworkQuality.Fair -> BannerInfo(
                            icon    = Icons.Default.SignalCellularAlt2Bar,
                            message = "Slow connection (${state.type}) — some features may be limited",
                            show    = true
                        )
                        NetworkQuality.Poor -> BannerInfo(
                            icon    = Icons.Default.SignalCellular0Bar,
                            message = when (state.type) {
                                "5G"           -> "Unstable 5G — switching to 4G..."
                                "2G", "Mobile" -> "Very slow connection — server may not be available"
                                else           -> "Poor connection — server may not be available"
                            },
                            show = true
                        )
                        NetworkQuality.Unknown -> BannerInfo(
                            icon    = Icons.Default.SignalCellularAlt,
                            message = "Connected via ${state.type}",
                            show    = true
                        )
                    }
                    is NetworkState.Ethernet -> BannerInfo(
                        icon    = Icons.Default.Cable,
                        message = "Connected via Ethernet",
                        show    = true
                    )
                    is NetworkState.Disconnected -> BannerInfo(
                        icon    = Icons.Default.WifiOff,
                        message = "No internet connection",
                        show    = true
                    )
                    is NetworkState.Unknown -> BannerInfo(
                        icon    = Icons.Default.WifiOff,
                        message = "",
                        show    = false
                    )
                }


                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(R.drawable.bg_app),
                        contentDescription = null,
                        modifier = Modifier
                            .matchParentSize()
                            .liquefiable(liquidState),
                        contentScale = ContentScale.Crop
                    )
                    BannerDemo(
                        bannerIcon    = bannerInfo.icon,
                        bannerMessage = bannerInfo.message,
                        showBanner    = bannerInfo.show,
                        liquidState   = liquidState
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        networkMonitor.start()
    }

    override fun onStop() {
        super.onStop()
        networkMonitor.stop()
    }
}

@Composable
fun BannerDemo(
    bannerIcon: ImageVector,
    bannerMessage: String,
    liquidState: LiquidState,
    showBanner: Boolean,
) {
    var showBanner by remember { mutableStateOf(false) }
    val slideOffset = remember { Animatable(1f) }
    val widthFraction = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textSlide = remember { Animatable(12f) }

    LaunchedEffect(showBanner) {
        if (showBanner) {
            slideOffset.snapTo(1f)
            widthFraction.snapTo(0f)
            textAlpha.snapTo(0f)
            textSlide.snapTo(12f)

            slideOffset.animateTo(0f, tween(400, easing = FastOutSlowInEasing))
            widthFraction.animateTo(1f, tween(500, easing = FastOutSlowInEasing))

            launch {
                textAlpha.animateTo(1f, tween(250, easing = FastOutSlowInEasing))
            }
            textSlide.animateTo(0f, tween(280, easing = FastOutSlowInEasing))

        } else {
            launch {
                textSlide.animateTo(12f, tween(150, easing = FastOutLinearInEasing))
            }
            textAlpha.animateTo(0f, tween(150, easing = FastOutLinearInEasing))
            widthFraction.animateTo(0f, tween(300, easing = FastOutLinearInEasing))
            slideOffset.animateTo(1f, tween(350, easing = FastOutLinearInEasing))
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val iconSize = 20.dp
        val horizontalPadding = 12.dp
        val compactWidth = iconSize + (horizontalPadding * 2)
        val bannerWidth = lerp(compactWidth, maxWidth - 32.dp, widthFraction.value)

        Column(
            modifier = Modifier
                .fillMaxSize().align(Alignment.Center),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(onClick = { showBanner = true }) {
                Text("Show Banner")
            }
        }

        if (showBanner || slideOffset.value < 1f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 25.dp, end = 16.dp)
                    .width(bannerWidth)
                    .graphicsLayer {
                        translationY = -(size.height + 16.dp.toPx()) * slideOffset.value
                    }
                    .liquid(liquidState) {
                        curve = 1f
                        frost = 1.dp
                        edge = 0.1f
                        tint = Color.White.copy(alpha = 0.03f)
                        shape = RoundedCornerShape(20.dp)
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPadding, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = bannerIcon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(iconSize)
                    )

                    if (widthFraction.value > 0.1f) {
                        Text(
                            text = bannerMessage,
                            color = Color.White.copy(alpha = textAlpha.value),
                            modifier = Modifier
                                .weight(1f)
                                .graphicsLayer {
                                    translationX = textSlide.value.dp.toPx()
                                    alpha = textAlpha.value
                                },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = {
                                showBanner = false
                                      },
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer { alpha = textAlpha.value }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}


@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    MyCostomNotificationTheme {
    }
}