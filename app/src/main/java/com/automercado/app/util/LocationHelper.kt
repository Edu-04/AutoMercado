package com.automercado.app.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import android.location.Geocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * Ubicación del usuario (permiso en tiempo de ejecución, como Marketplace de Facebook).
 * La ubicación EXACTA nunca se guarda en los productos: se difumina dentro de un radio de 1 km.
 */
object LocationHelper {

    const val FUZZ_METERS = 1000.0

    val PERMISSIONS = arrayOf(
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION
    )

    fun hasPermission(context: Context): Boolean =
        PERMISSIONS.any {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }

    /** Ubicación actual del teléfono (o la última conocida). Null si no hay permiso/GPS. */
    @SuppressLint("MissingPermission")
    suspend fun currentLocation(context: Context): Location? {
        if (!hasPermission(context)) return null
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context.applicationContext)
            withTimeoutOrNull(8000) {
                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null).await()
            } ?: client.lastLocation.await()
        } catch (e: Exception) {
            null
        }
    }

    /** Mueve el punto un valor aleatorio de 0 a 1 km: ubicación aproximada, nunca la exacta. */
    fun fuzz(lat: Double, lng: Double): Pair<Double, Double> {
        val distance = FUZZ_METERS * sqrt(Math.random())      // uniforme dentro del círculo
        val angle = Math.random() * 2 * Math.PI
        val dLat = distance * cos(angle) / 111_320.0
        val dLng = distance * Math.sin(angle) / (111_320.0 * cos(Math.toRadians(lat)).coerceAtLeast(0.01))
        return Pair(round5(lat + dLat), round5(lng + dLng))
    }

    private fun round5(v: Double) = Math.round(v * 100_000.0) / 100_000.0

    /** Distancia en kilómetros entre dos puntos. */
    fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = FloatArray(1)
        Location.distanceBetween(lat1, lng1, lat2, lng2, r)
        return r[0] / 1000.0
    }

    fun formatKm(km: Double): String = when {
        km < 1.0 -> "a menos de 1 km"
        km < 10.0 -> String.format(java.util.Locale.US, "a %.1f km", km)
        else -> "a ${km.toInt()} km"
    }

    /** Municipio y departamento según la ubicación (ej. "Apopa, San Salvador"). Necesita internet. */
    @Suppress("DEPRECATION")
    suspend fun placeName(context: Context, lat: Double, lng: Double): String? =
        withContext(Dispatchers.IO) {
            try {
                if (!Geocoder.isPresent()) return@withContext null
                val a = Geocoder(context.applicationContext, Locale("es", "SV"))
                    .getFromLocation(lat, lng, 1)?.firstOrNull() ?: return@withContext null
                val town = a.locality ?: a.subAdminArea ?: a.subLocality
                val dept = a.adminArea
                    ?.replace("Departamento de ", "")
                    ?.replace(" Department", "")
                    ?.trim()
                listOfNotNull(town, dept).distinct().joinToString(", ").ifBlank { null }
            } catch (e: Exception) {
                null
            }
        }
}
