package com.calculator.app.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.calculator.app.domain.tools.UnitConverterEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Currency
import java.util.Locale
import kotlin.coroutines.resume

object CurrencyLocationHelper {

    private const val PREFS_NAME = "currency_location_prefs"
    private const val KEY_LOCATION_PROMPTED = "approx_location_prompted"

    fun hasCoarseLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    fun shouldPromptLocationOnce(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getBoolean(KEY_LOCATION_PROMPTED, false)
    }

    fun markLocationPrompted(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LOCATION_PROMPTED, true)
            .apply()
    }

    internal fun countryCodeToCurrencyCode(countryCode: String?): String? {
        if (countryCode.isNullOrBlank()) return null
        val normalized = countryCode.trim().uppercase(Locale.US)
        if (normalized.length != 2 || !normalized.all { it in 'A'..'Z' }) return null

        return try {
            val code = Currency.getInstance(Locale("", normalized)).currencyCode
            if (UnitConverterEngine.DEFAULT_CURRENCY_RATES.containsKey(code)) code else null
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun detectApproxCurrencyCode(context: Context): String? = withContext(Dispatchers.IO) {
        val countryFromLocation = if (hasCoarseLocationPermission(context)) {
            resolveCountryFromCoarseLocation(context)
        } else {
            null
        }

        val countryCode = countryFromLocation
            ?: resolveCountryFromNetworkOrLocale(context)

        countryCodeToCurrencyCode(countryCode)
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveCountryFromCoarseLocation(context: Context): String? {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null

        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }

        var bestLocation: Location? = null
        for (provider in providers) {
            try {
                val loc = locationManager.getLastKnownLocation(provider)
                if (loc != null && (bestLocation == null || loc.time > bestLocation.time)) {
                    bestLocation = loc
                }
            } catch (_: SecurityException) {
            } catch (_: IllegalArgumentException) {
            }
        }

        val location = bestLocation ?: return null
        if (!Geocoder.isPresent()) return null

        return geocodeCountryCode(context, location.latitude, location.longitude)
    }

    private suspend fun geocodeCountryCode(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? {
        val geocoder = Geocoder(context, Locale.US)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                try {
                    geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (cont.isActive) {
                                cont.resume(addresses.firstOrNull()?.countryCode)
                            }
                        }

                        override fun onError(errorMessage: String?) {
                            if (cont.isActive) {
                                cont.resume(null)
                            }
                        }
                    })
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        } else {
            try {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()?.countryCode
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun resolveCountryFromNetworkOrLocale(context: Context): String? {
        try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val networkCountry = tm?.networkCountryIso?.takeIf { it.isNotBlank() }
                ?: tm?.simCountryIso?.takeIf { it.isNotBlank() }
            if (networkCountry != null) return networkCountry
        } catch (_: Exception) {
        }
        return Locale.getDefault().country.takeIf { it.isNotBlank() }
    }
}
