package com.mnml.launcher.data.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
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
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs

sealed interface WeatherFetchResult {
    data class Success(val snapshot: WeatherSnapshot) : WeatherFetchResult
    data object NeedsLocationPermission : WeatherFetchResult
    data object NeedsManualCity : WeatherFetchResult
    data class Error(val message: String) : WeatherFetchResult
}

/**
 * Coordinates weather fetching via Yr.no (MET Norway, default) or Open-Meteo with
 * automatic fallback, fresh Android LocationManager resolution, reverse geocoding,
 * and DataStore caching (20-minute TTL).
 */
class WeatherRepository(
    private val context: Context,
    private val prefsRepo: PreferencesRepository
) {
    companion object {
        private const val CACHE_TTL_MS = 20L * 60L * 1000L
        private const val FRESH_LOCATION_MAX_AGE_MS = 10L * 60L * 1000L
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
        if (!force &&
            cached != null &&
            cached.provider == prefs.weatherProvider &&
            (now - cached.updatedAtMillis) < CACHE_TTL_MS
        ) {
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
                val location = resolveValidLocation(forceFresh = force)
                    ?: return@withContext cached?.let { WeatherFetchResult.Success(it) }
                        ?: WeatherFetchResult.Error("Location unavailable — try manual city")
                val cityName = reverseGeocodeCity(location.latitude, location.longitude)
                    ?: String.format(Locale.US, "%.2f, %.2f", location.latitude, location.longitude)
                Triple(location.latitude, location.longitude, cityName)
            }
        }

        val primary = prefs.weatherProvider
        val fallback = if (primary == WeatherProvider.YR_NO) {
            WeatherProvider.OPEN_METEO
        } else {
            WeatherProvider.YR_NO
        }

        val fetched = runCatching {
            fetchFromProvider(primary, coords.first, coords.second, coords.third, now)
        }.recoverCatching {
            fetchFromProvider(fallback, coords.first, coords.second, coords.third, now)
        }

        return@withContext fetched.fold(
            onSuccess = { snapshot ->
                prefsRepo.saveCachedWeather(snapshot)
                WeatherFetchResult.Success(snapshot)
            },
            onFailure = { error ->
                if (cached != null && !force) {
                    WeatherFetchResult.Success(cached)
                } else {
                    WeatherFetchResult.Error(error.message ?: "Weather unavailable")
                }
            }
        )
    }

    private fun fetchFromProvider(
        provider: WeatherProvider,
        lat: Double,
        lon: Double,
        locationLabel: String,
        nowMillis: Long
    ): WeatherSnapshot = when (provider) {
        WeatherProvider.YR_NO -> YrNoClient.fetchCurrentWeather(lat, lon, locationLabel, nowMillis)
        WeatherProvider.OPEN_METEO -> OpenMeteoClient.fetchCurrentWeather(lat, lon, locationLabel, nowMillis)
            .copy(provider = WeatherProvider.OPEN_METEO)
    }

    suspend fun searchCities(query: String): List<CitySearchResult> = withContext(Dispatchers.IO) {
        runCatching { OpenMeteoClient.searchCities(query) }.getOrDefault(emptyList())
    }

    private fun isValidCoordinate(loc: Location): Boolean {
        if (loc.latitude.isNaN() || loc.longitude.isNaN()) return false
        // Guard against null-island (0.0, 0.0) default bogus fixes
        if (abs(loc.latitude) < 0.001 && abs(loc.longitude) < 0.001) return false
        return loc.latitude in -90.0..90.0 && loc.longitude in -180.0..180.0
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveValidLocation(forceFresh: Boolean): Location? {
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
            .filter { isValidCoordinate(it) }
            .maxByOrNull { it.time }

        if (!forceFresh &&
            bestLastKnown != null &&
            (System.currentTimeMillis() - bestLastKnown.time) < FRESH_LOCATION_MAX_AGE_MS
        ) {
            return bestLastKnown
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val activeProviders = providers.filter { it != LocationManager.PASSIVE_PROVIDER }
            for (provider in activeProviders) {
                val fresh = withTimeoutOrNull(5_000L) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val signal = CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        runCatching {
                            lm.getCurrentLocation(
                                provider,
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
                if (fresh != null && isValidCoordinate(fresh)) {
                    return fresh
                }
            }
        }

        return bestLastKnown
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocodeCity(lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        return runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val addr = addresses?.firstOrNull() ?: return@runCatching null
            addr.locality
                ?: addr.subAdminArea
                ?: addr.adminArea
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }
}
