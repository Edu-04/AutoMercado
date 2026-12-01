package com.automercado.app.util

import android.content.Context
import androidx.core.content.edit

/**
 * SharedPreferences: punto 3 (checkbox "Recordar datos") y sesión activa.
 */
class SessionManager(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("automercado_prefs", Context.MODE_PRIVATE)

    // --- Sesión activa (usuario con el que se inició sesión) ---
    var loggedInEmail: String?
        get() = prefs.getString(KEY_LOGGED_EMAIL, null)
        set(value) = prefs.edit { putString(KEY_LOGGED_EMAIL, value) }

    fun logout() = prefs.edit { remove(KEY_LOGGED_EMAIL) }

    // --- Última vez que se abrieron las notificaciones (para el punto rojo de la campana) ---
    var lastSeenNotif: Long
        get() = prefs.getLong(KEY_LAST_SEEN, 0L)
        set(value) = prefs.edit { putLong(KEY_LAST_SEEN, value) }

    // --- Ubicación del usuario (última conocida) y radio de búsqueda ---
    var lastLat: Double?
        get() = if (prefs.contains(KEY_LAT)) java.lang.Double.longBitsToDouble(prefs.getLong(KEY_LAT, 0L)) else null
        set(v) = prefs.edit { if (v == null) remove(KEY_LAT) else putLong(KEY_LAT, java.lang.Double.doubleToRawLongBits(v)) }

    var lastLng: Double?
        get() = if (prefs.contains(KEY_LNG)) java.lang.Double.longBitsToDouble(prefs.getLong(KEY_LNG, 0L)) else null
        set(v) = prefs.edit { if (v == null) remove(KEY_LNG) else putLong(KEY_LNG, java.lang.Double.doubleToRawLongBits(v)) }

    /** Filtros de Inicio: rango de precio (1000 = sin tope) y estado ("" = todos). */
    var priceMin: Int
        get() = prefs.getInt(KEY_PMIN, 0)
        set(v) = prefs.edit { putInt(KEY_PMIN, v) }
    var priceMax: Int
        get() = prefs.getInt(KEY_PMAX, 1000)
        set(v) = prefs.edit { putInt(KEY_PMAX, v) }
    var filterEstado: String
        get() = prefs.getString(KEY_FESTADO, "") ?: ""
        set(v) = prefs.edit { putString(KEY_FESTADO, v) }

    var lastPlace: String?
        get() = prefs.getString(KEY_PLACE, null)
        set(v) = prefs.edit { putString(KEY_PLACE, v) }

    /** Radio de búsqueda en km; 0 = sin límite. */
    var radiusKm: Int
        get() = prefs.getInt(KEY_RADIUS, 25)
        set(v) = prefs.edit { putInt(KEY_RADIUS, v) }

    /** Ya se mostró la explicación del permiso de ubicación. */
    var askedLocation: Boolean
        get() = prefs.getBoolean(KEY_ASKED_LOC, false)
        set(v) = prefs.edit { putBoolean(KEY_ASKED_LOC, v) }

    // --- "Recordar mis datos" en el login ---
    fun saveRemembered(email: String, password: String) {
        prefs.edit {
            putBoolean(KEY_REMEMBER, true)
            putString(KEY_REMEMBER_EMAIL, email)
            putString(KEY_REMEMBER_PASS, password)
        }
    }

    fun clearRemembered() {
        prefs.edit {
            putBoolean(KEY_REMEMBER, false)
            remove(KEY_REMEMBER_EMAIL)
            remove(KEY_REMEMBER_PASS)
        }
    }

    val isRemembered: Boolean get() = prefs.getBoolean(KEY_REMEMBER, false)
    val rememberedEmail: String? get() = prefs.getString(KEY_REMEMBER_EMAIL, null)
    val rememberedPassword: String? get() = prefs.getString(KEY_REMEMBER_PASS, null)

    companion object {
        private const val KEY_LOGGED_EMAIL = "logged_email"
        private const val KEY_LAST_SEEN = "last_seen_notif"
        private const val KEY_LAT = "last_lat"
        private const val KEY_LNG = "last_lng"
        private const val KEY_PMIN = "price_min"
        private const val KEY_PMAX = "price_max"
        private const val KEY_FESTADO = "filter_estado"
        private const val KEY_PLACE = "last_place"
        private const val KEY_RADIUS = "radius_km"
        private const val KEY_ASKED_LOC = "asked_location"
        private const val KEY_REMEMBER = "remember_enabled"
        private const val KEY_REMEMBER_EMAIL = "remember_email"
        private const val KEY_REMEMBER_PASS = "remember_pass"
    }
}
