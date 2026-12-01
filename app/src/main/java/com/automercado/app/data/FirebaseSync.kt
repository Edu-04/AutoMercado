package com.automercado.app.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await

/**
 * Envoltorio sobre Firestore. No revienta si Firebase no está configurado
 * (la app sigue funcionando en modo local).
 */
object FirebaseSync {

    private const val USERS_COLLECTION = "usuarios"
    private const val REPUESTOS_COLLECTION = "repuestos"

    fun isConfigured(context: Context): Boolean =
        try {
            FirebaseApp.getApps(context.applicationContext).isNotEmpty() &&
                FirebaseApp.getInstance().options.projectId != null
        } catch (e: Exception) {
            false
        }

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun db(): FirebaseFirestore = FirebaseFirestore.getInstance()

    suspend fun pushUser(context: Context, user: UserEntity): Boolean {
        if (!isConfigured(context) || !isOnline(context)) return false
        return try {
            val data = mapOf(
                "email" to user.email,
                "nombre" to user.nombre,
                "passwordHash" to user.passwordHash,
                "updatedAt" to user.updatedAt
            )
            db().collection(USERS_COLLECTION).document(user.email).set(data).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Permite iniciar sesión en un dispositivo nuevo con una cuenta creada en otro. */
    suspend fun fetchUser(context: Context, email: String): UserEntity? {
        if (!isConfigured(context) || !isOnline(context)) return null
        return try {
            val d = db().collection(USERS_COLLECTION).document(email).get().await()
            if (!d.exists()) null
            else UserEntity(
                email = d.getString("email") ?: email,
                nombre = d.getString("nombre") ?: "",
                passwordHash = d.getString("passwordHash") ?: "",
                updatedAt = d.getLong("updatedAt") ?: 0L,
                pendingSync = false
            )
        } catch (e: Exception) {
            null
        }
    }

    suspend fun pushRepuesto(context: Context, repuesto: RepuestoEntity): Boolean {
        if (!isConfigured(context) || !isOnline(context)) return false
        return try {
            if (repuesto.deleted) {
                db().collection(REPUESTOS_COLLECTION).document(repuesto.id).delete().await()
            } else {
                val data = mapOf(
                    "id" to repuesto.id,
                    "nombre" to repuesto.nombre,
                    "categoria" to repuesto.categoria,
                    "precio" to repuesto.precio,
                    "estado" to repuesto.estado,
                    "descripcion" to repuesto.descripcion,
                    "marca" to repuesto.marca,
                    "modelo" to repuesto.modelo,
                    "vendido" to repuesto.vendido,
                    "ownerEmail" to repuesto.ownerEmail,
                    "ownerName" to repuesto.ownerName,
                    "fotos" to com.automercado.app.util.ImageUtil.split(repuesto.fotos),
                    "lat" to repuesto.lat,
                    "lng" to repuesto.lng,
                    "lugar" to repuesto.lugar,
                    "updatedAt" to repuesto.updatedAt
                )
                // merge: conserva el contador de vistas, que lo suben otros usuarios
                db().collection(REPUESTOS_COLLECTION).document(repuesto.id).set(data, SetOptions.merge()).await()
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Suma una vista a la publicación (sin esperar respuesta: funciona también sin internet). */
    fun incrementViews(context: Context, id: String) {
        if (!isConfigured(context)) return
        try {
            db().collection(REPUESTOS_COLLECTION).document(id)
                .update("vistas", FieldValue.increment(1))
        } catch (e: Exception) {
            // sin Firebase: solo cuenta local
        }
    }

    /**
     * Escucha en tiempo real TODOS los productos publicados en la nube. Así, cuando otro
     * usuario publica algo, aparece en la pantalla principal de los demás.
     * Devuelve null si Firebase no está configurado.
     */
    fun listenRepuestos(
        context: Context,
        onChanges: (upserts: List<RepuestoEntity>, removedIds: List<String>) -> Unit
    ): ListenerRegistration? {
        if (!isConfigured(context)) return null
        return db().collection(REPUESTOS_COLLECTION).addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null) return@addSnapshotListener
            val upserts = mutableListOf<RepuestoEntity>()
            val removed = mutableListOf<String>()
            for (change in snapshot.documentChanges) {
                val d = change.document
                if (change.type == DocumentChange.Type.REMOVED) {
                    removed.add(d.id)
                } else {
                    upserts.add(
                        RepuestoEntity(
                            id = d.getString("id") ?: d.id,
                            nombre = d.getString("nombre") ?: "",
                            categoria = d.getString("categoria") ?: "",
                            precio = d.getDouble("precio") ?: 0.0,
                            estado = d.getString("estado") ?: "",
                            descripcion = d.getString("descripcion") ?: "",
                            marca = d.getString("marca") ?: "",
                            modelo = d.getString("modelo") ?: "",
                            vendido = d.getBoolean("vendido") ?: false,
                            vistas = (d.getLong("vistas") ?: 0L).toInt(),
                            ownerEmail = d.getString("ownerEmail") ?: "",
                            ownerName = d.getString("ownerName") ?: "",
                            fotos = (d.get("fotos") as? List<*>)?.filterIsInstance<String>()?.joinToString("|") ?: "",
                            lat = d.getDouble("lat"),
                            lng = d.getDouble("lng"),
                            lugar = d.getString("lugar") ?: "",
                            updatedAt = d.getLong("updatedAt") ?: 0L,
                            pendingSync = false,
                            deleted = false
                        )
                    )
                }
            }
            onChanges(upserts, removed)
        }
    }
}
