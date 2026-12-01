package com.automercado.app

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import com.automercado.app.data.AppRepository
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AutoMercadoApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)

        try {
            FirebaseApp.initializeApp(this)
        } catch (e: Exception) {
            Log.w("AutoMercadoApp", "Firebase no configurado todavía: ${e.message}")
        }

        // Punto 9: cuando vuelve el internet, los cambios pendientes se suben solos.
        try {
            val cm = getSystemService(ConnectivityManager::class.java)
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    appScope.launch {
                        try {
                            AppRepository(applicationContext).syncPendingChanges()
                        } catch (e: Exception) {
                            Log.w("AutoMercadoApp", "Sync automático falló: ${e.message}")
                        }
                    }
                }
            })
        } catch (e: Exception) {
            Log.w("AutoMercadoApp", "No se pudo registrar el monitor de red: ${e.message}")
        }
    }
}
