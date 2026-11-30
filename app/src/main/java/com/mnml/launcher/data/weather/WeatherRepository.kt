package com.mnml.launcher.data.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.mnml.launcher.data.prefs.LauncherPreferences
import com.mnml.launcher.data.prefs.PreferencesRepository
import com.mnml.launcher.data.prefs.WeatherMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

sealed interface WeatherFetchResult {
    data class Success(val snapshot: WeatherSnapshot) : WeatherFetchResult
    data object NeedsLocationPermission : WeatherFetchResult
    data object NeedsManualCity : WeatherFetchResult
    data class Error(val message: String) : WeatherFetchResult
}

/**
 * Coordinates Open-Meteo weather fetching with Android's lightweight LocationManager
 * and DataStore caching (30-minute TTL).
 */
class WeatherRepository(
    private val context: Context,
    private val prefsRepo: PreferencesRepository
) {
    companion object {
        private const val CACHE_TTL_MS = 30L * 60L * 1000L
    }

    val cachedWeatherFlow: Flow<WeatherSnapshot?> = prefsRepo.cachedWeatherFlow

    fun hasLocationPermission(): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    suspend fun refreshWeather(
        prefs: LauncherPreferences,
        force: Boolean = false
    ): WeatherFetchResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cached = prefsRepo.getCachedWeather()
        if (!force && cached != null && (now - cached.updatedAtMillis) < CACHE_TTL_MS) {
            return@withContext WeatherFetchResult.Success(cached)
        }

        val coords: Triple<Double, Double, String> = when (prefs.weatherMode) {
            WeatherMode.MANUAL_CITY -> {
                val lat = prefs.manualLat
                val lon = prefs.manualLon
                if (lat == null || lon == null) {
                    return@withContext WeatherFetchResult.NeedsManualCity
                }
                Triple(lat, lon, prefs.manualCityName)
            }

            WeatherMode.AUTO_GPS -> {
                if (!hasLocationPermission()) {
                    return@withContext WeatherFetchResult.NeedsLocationPermission
                }
                val location = resolveCoarseLocation()
                    ?: return@withContext cached?.let { WeatherFetchResult.Success(it) }
                        ?: WeatherFetchResult.Error("Location unavailable")
                Triple(location.latitude, location.longitude, "")
            }
        }

        return@withContext runCatching {
            val snapshot = OpenMeteoClient.fetchCurrentWeather(
                latitude = coords.first,
                longitude = coords.second,
                locationLabel = coords.third,
                nowMillis = now
            )
            prefsRepo.saveCachedWeather(snapshot)
            WeatherFetchResult.Success(snapshot)
        }.getOrElse { error ->
            if (cached != null && !force) {
                WeatherFetchResult.Success(cached)
            } else {
                WeatherFetchResult.Error(error.message ?: "Weather unavailable")
            }
        }
    }

    suspend fun searchCities(query: String): List<CitySearchResult> = withContext(Dispatchers.IO) {
        runCatching { OpenMeteoClient.searchCities(query) }.getOrDefault(emptyList())
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveCoarseLocation(): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }.filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

        val bestLastKnown = providers
            .mapNotNull { provider -> runCatching { lm.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }

        // If we have a recent fix (< 30 min old), avoid waking GPS/network radios at all.
        if (bestLastKnown != null && (System.currentTimeMillis() - bestLastKnown.time) < CACHE_TTL_MS) {
            return bestLastKnown
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && providers.isNotEmpty()) {
            val primaryProvider = providers.first()
            val fresh = withTimeoutOrNull(6_000L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    runCatching {
                        lm.getCurrentLocation(
                            primaryProvider,
                            signal,
                            context.mainExecutor
                        ) { location ->
                            if (cont.isActive) cont.resume(location)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
            if (fresh != null) return fresh
        }

        return bestLastKnown
    }
}
