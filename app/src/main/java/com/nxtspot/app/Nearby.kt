package com.nxtspot.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// Straight-line distance, not road distance
fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
    return 2 * 6371.0 * asin(sqrt(a))
}

fun formatKm(km: Double): String = if (km < 1) "under 1 km" else String.format(Locale.US, "%.1f km", km)

fun hasLocationPermission(context: Context) =
    context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

// Approximate location only. It stays on the phone.
fun readLocation(context: Context, onResult: (Location?) -> Unit) {
    if (!hasLocationPermission(context)) return onResult(null)
    val manager = context.getSystemService(LocationManager::class.java)
    try {
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { manager.isProviderEnabled(it) }
        val last = providers.firstNotNullOfOrNull { manager.getLastKnownLocation(it) }
        val provider = providers.firstOrNull()
        if (Build.VERSION.SDK_INT >= 30 && provider != null) {
            manager.getCurrentLocation(provider, null, context.mainExecutor) { onResult(it ?: last) }
        } else onResult(last)
    } catch (_: SecurityException) {
        onResult(null)
    }
}
