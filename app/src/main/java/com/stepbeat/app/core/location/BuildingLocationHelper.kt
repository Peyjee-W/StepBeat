package com.stepbeat.app.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.stepbeat.app.data.db.entity.BuildingProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class CurrentPlaceSnapshot(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val wifiSsid: String? = null,
    val suggestedName: String? = null,
) {
    val hasCoordinates: Boolean get() = latitude != null && longitude != null
}

/**
 * 兼容 GMS FusedLocationProviderClient 与无 GMS 设备原生 LocationManager 的轻量定位助手，
 * 支持 150 米地理围栏与 Wi-Fi SSID 双重匹配，并调用 Geocoder 提供可自由修改的参考地名。
 */
class BuildingLocationHelper(private val context: Context) {

    private val appContext = context.applicationContext

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    suspend fun fetchCurrentPlace(includeGeocode: Boolean = false): CurrentPlaceSnapshot = withContext(Dispatchers.IO) {
        if (!hasLocationPermission()) return@withContext CurrentPlaceSnapshot()

        val ssid = readCurrentWifiSsid()
        val loc = fetchLocationFusedOrNative()
        val suggested = if (includeGeocode && loc != null) {
            reverseGeocode(loc.latitude, loc.longitude)
        } else {
            null
        }
        CurrentPlaceSnapshot(
            latitude = loc?.latitude,
            longitude = loc?.longitude,
            wifiSsid = ssid,
            suggestedName = suggested,
        )
    }

    fun matchBuilding(
        buildings: List<BuildingProfileEntity>,
        place: CurrentPlaceSnapshot,
    ): BuildingProfileEntity? {
        // 1. 优先精确匹配 Wi-Fi SSID
        if (!place.wifiSsid.isNullOrBlank()) {
            buildings.firstOrNull {
                !it.wifiSsid.isNullOrBlank() && it.wifiSsid.equals(place.wifiSsid, ignoreCase = true)
            }?.let { return it }
        }
        // 2. 其次 150 米地理围栏匹配最近楼栋
        val lat = place.latitude ?: return null
        val lng = place.longitude ?: return null
        return buildings
            .filter { it.latitude != null && it.longitude != null }
            .map { b -> b to haversineMeters(lat, lng, b.latitude!!, b.longitude!!) }
            .filter { (_, dist) -> dist <= 150.0 }
            .minByOrNull { (_, dist) -> dist }
            ?.first
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchLocationFusedOrNative(): Location? {
        // 先尝试 GMS FusedLocationProviderClient（带 3.5 秒超时，无 GMS 自动降级）
        val fusedLoc = try {
            val client = LocationServices.getFusedLocationProviderClient(appContext)
            withTimeoutOrNull(3_500L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                        .addOnSuccessListener { l -> if (cont.isActive) cont.resume(l) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                }
            } ?: withTimeoutOrNull(1_500L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    client.lastLocation
                        .addOnSuccessListener { l -> if (cont.isActive) cont.resume(l) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                }
            }
        } catch (_: Throwable) {
            null
        }
        if (fusedLoc != null) return fusedLoc

        // 降级：原生 LocationManager（华为/无 GMS 国产机型 100% 兼容）
        return try {
            val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
            )
            providers.mapNotNull { p ->
                try {
                    if (lm.isProviderEnabled(p)) lm.getLastKnownLocation(p) else null
                } catch (_: Exception) {
                    null
                }
            }.maxByOrNull { it.time }
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun readCurrentWifiSsid(): String? {
        return try {
            val wm = appContext.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null
            val raw = wm.connectionInfo?.ssid?.trim()?.removePrefix("\"")?.removeSuffix("\"") ?: return null
            if (raw.isBlank() || raw.equals("<unknown ssid>", ignoreCase = true)) null else raw
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocode(lat: Double, lng: Double): String? {
        return try {
            if (!Geocoder.isPresent()) return null
            val geocoder = Geocoder(appContext, Locale.CHINA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                var result: String? = null
                val latch = java.util.concurrent.CountDownLatch(1)
                geocoder.getFromLocation(lat, lng, 1) { list ->
                    val addr = list.firstOrNull()
                    result = addr?.featureName?.takeIf { it.isNotBlank() }
                        ?: addr?.thoroughfare?.takeIf { it.isNotBlank() }
                        ?: addr?.subLocality
                    latch.countDown()
                }
                latch.await(2, java.util.concurrent.TimeUnit.SECONDS)
                result
            } else {
                val addr = geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
                addr?.featureName?.takeIf { it.isNotBlank() }
                    ?: addr?.thoroughfare?.takeIf { it.isNotBlank() }
                    ?: addr?.subLocality
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        fun formatCoordinates(lat: Double, lng: Double): String {
            val ns = if (lat >= 0) "N" else "S"
            val ew = if (lng >= 0) "E" else "W"
            return "%.2f°%s · %.2f°%s".format(kotlin.math.abs(lat), ns, kotlin.math.abs(lng), ew)
        }

        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6_371_000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return r * c
        }
    }
}
