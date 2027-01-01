package com.curolia.app.ui.map

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.locationbutton.compose.LocationButton
import androidx.core.locationbutton.compose.LocationButtonTextType
import com.curolia.app.nav.LocalScreenInFront
import kotlin.coroutines.resume
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** How old a known position may be, and how long to wait for a new one (as in `native-geolocation.ts`). */
private const val LOCATE_MAX_AGE_MILLIS = 30_000L
private const val LOCATE_TIMEOUT_MILLIS = 12_000L

/** From this Android version on, precise location only comes through the button Android draws. */
private const val SYSTEM_BUTTON_SDK = 37

/** The room Android keeps on each side of the button it draws; 4 dp is the least it accepts. */
private val SYSTEM_BUTTON_ROOM = 4.dp

/** The web app's words for what can go wrong. */
const val LOCATION_DENIED = "Location permission denied."
const val LOCATION_OFF = "Turn on location on your device and try again."
const val LOCATION_TIMED_OUT = "Location request timed out."
const val LOCATION_FAILED = "Could not get your location."

/** Where the person is, or why that is not known. */
sealed interface Located {
    data class At(val spot: LngLat) : Located
    data class Failed(val message: String) : Located
}

/**
 * The providers to ask, best first: Android's mix of all of them, then the network, then GPS.
 * They are all asked at once, because a phone without Google's services answers on GPS only.
 */
fun locationProviders(enabled: List<String>, sdk: Int = Build.VERSION.SDK_INT): List<String> =
    listOfNotNull(
        LocationManager.FUSED_PROVIDER.takeIf { sdk >= Build.VERSION_CODES.S },
        LocationManager.NETWORK_PROVIDER,
        LocationManager.GPS_PROVIDER,
    ).filter { it in enabled }

/** Asks Android where the phone is. The person must have allowed it already. */
suspend fun ownPosition(context: Context): Located {
    val manager = context.getSystemService(LocationManager::class.java)
    if (manager == null || !LocationManagerCompat.isLocationEnabled(manager)) return Located.Failed(LOCATION_OFF)
    val providers = locationProviders(manager.getProviders(true))
    if (providers.isEmpty()) return Located.Failed(LOCATION_OFF)
    return try {
        val known = providers.firstNotNullOfOrNull { provider ->
            manager.getLastKnownLocation(provider)?.takeIf {
                SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos < LOCATE_MAX_AGE_MILLIS * 1_000_000
            }
        }
        val found = known
            ?: withTimeoutOrNull(LOCATE_TIMEOUT_MILLIS) {
                // The first provider with an answer wins; the others are told to stop.
                channelFlow {
                    for (provider in providers) launch { current(context, manager, provider)?.let { send(it) } }
                }.first()
            }
            ?: return Located.Failed(LOCATION_TIMED_OUT)
        Located.At(LngLat(found.longitude, found.latitude))
    } catch (denied: SecurityException) {
        Located.Failed(LOCATION_DENIED)
    }
}

private suspend fun current(context: Context, manager: LocationManager, provider: String): Location? =
    suspendCancellableCoroutine { waiting ->
        val signal = CancellationSignal()
        waiting.invokeOnCancellation { signal.cancel() }
        LocationManagerCompat.getCurrentLocation(manager, provider, signal, ContextCompat.getMainExecutor(context)) {
            if (waiting.isActive) waiting.resume(it)
        }
    }

private fun allowed(context: Context) =
    listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

/**
 * The map's "My location" button. Up to Android 16 it is our own button, which asks for the
 * permission. From Android 17 it is the button Android draws itself: a tap on it is the
 * permission. Android draws that one in a layer above the whole app, so while a sheet or another
 * screen covers the map ([covered]), a button of ours that looks like it takes its place.
 */
@Composable
fun LocateButton(covered: Boolean, onLocated: (LngLat) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun tell(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    fun answered(granted: Boolean) {
        Log.i("CuroliaMap", "Location ${if (granted) "allowed" else "denied"}")
        if (!granted) return tell(LOCATION_DENIED)
        scope.launch {
            when (val located = ownPosition(context)) {
                is Located.At -> {
                    Log.i("CuroliaMap", "Showing the phone's own position")
                    onLocated(located.spot)
                }
                is Located.Failed -> {
                    Log.w("CuroliaMap", "No position: ${located.message}")
                    tell(located.message)
                }
            }
        }
    }
    if (Build.VERSION.SDK_INT >= SYSTEM_BUTTON_SDK && (covered || !LocalScreenInFront.current)) {
        RoundButton(LocateIcon, "My location") {}
    } else if (Build.VERSION.SDK_INT >= SYSTEM_BUTTON_SDK) {
        Box(Modifier.size(ROUND_BUTTON_SIZE), contentAlignment = Alignment.Center) {
            // A button of ours without an icon lies below it, for the shadow that Android's lacks.
            Box(Modifier.floating(CircleShape).size(ROUND_BUTTON_SIZE))
            LocationButton(
                // Android keeps room around what it draws, so it gets that much more than our buttons.
                modifier = Modifier.requiredSize(ROUND_BUTTON_SIZE + SYSTEM_BUTTON_ROOM * 2),
                backgroundColor = MaterialTheme.colorScheme.surface,
                strokeColor = MaterialTheme.colorScheme.outlineVariant,
                strokeWidth = 1.dp,
                cornerRadius = ROUND_BUTTON_SIZE / 2,
                pressedCornerRadius = ROUND_BUTTON_SIZE / 2,
                iconTint = MaterialTheme.colorScheme.onSurface,
                textType = LocationButtonTextType.None,
                clickablePadding = PaddingValues(SYSTEM_BUTTON_ROOM),
                onError = {
                    Log.w("CuroliaMap", "Android's location button failed", it)
                    tell(LOCATION_FAILED)
                },
                onPermissionResult = ::answered,
            )
        }
    } else {
        val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answers ->
            answered(answers.values.any { it })
        }
        RoundButton(LocateIcon, "My location") {
            if (allowed(context)) {
                answered(true)
            } else {
                ask.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
            }
        }
    }
}
