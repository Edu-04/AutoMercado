package com.automercado.app.data

import android.content.Context
import com.automercado.app.util.ImageUtil
import com.automercado.app.util.PasswordUtil
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * Punto único de acceso a los datos. Aplica el patrón "offline-first":
 * toda escritura se guarda primero en Room (local) y luego intenta
 * subirse a Firestore (remoto). Si falla o no hay internet, la fila
 * queda con pendingSync = true (punto 9) y se puede reintentar luego
 * con [syncPendingChanges], que se llama desde la pantalla de Perfil.
 */
class AppRepository(private val context: Context) {

    private val db = AppDatabase.getInstance(context)
    private val userDao = db.userDao()
    private val repuestoDao = db.repuestoDao()
    private val favoritoDao = db.favoritoDao()

    // ---------------- Usuarios (login / registro / perfil) ----------------

    data class RegisterResult(val success: Boolean, val message: String)

    suspend fun register(email: String, nombre: String, rawPassword: String): RegisterResult {
        val normalizedEmail = email.trim().lowercase()
        if (userDao.findByEmail(normalizedEmail) != null) {
            return RegisterResult(false, "Ya existe una cuenta con ese correo.")
        }
        val user = UserEntity(
            email = normalizedEmail,
            nombre = nombre.trim(),
            passwordHash = PasswordUtil.hash(rawPassword),
            pendingSync = true
        )
        userDao.upsert(user)
        val uploaded = FirebaseSync.pushUser(context, user)
        if (uploaded) userDao.setPendingSync(normalizedEmail, false)
        return RegisterResult(true, if (uploaded) "Cuenta creada y sincronizada." else "Cuenta creada en el dispositivo. Se sincronizará cuando haya internet.")
    }

    data class LoginResult(val success: Boolean, val message: String)

    suspend fun login(email: String, rawPassword: String): LoginResult {
        val normalizedEmail = email.trim().lowercase()
        var user = userDao.findByEmail(normalizedEmail)
        if (user == null) {
            // Cuenta creada en otro dispositivo: se intenta traer desde Firestore.
            val remote = FirebaseSync.fetchUser(context, normalizedEmail)
            if (remote != null) {
                userDao.upsert(remote)
                user = remote
            }
        }
        if (user == null) {
            return LoginResult(false, "No existe una cuenta con ese correo. Regístrate primero.")
        }
        return if (user.passwordHash == PasswordUtil.hash(rawPassword)) {
            LoginResult(true, "Bienvenido, ${user.nombre}")
        } else {
            LoginResult(false, "Contraseña incorrecta.")
        }
    }

    suspend fun getUser(email: String): UserEntity? = userDao.findByEmail(email.trim().lowercase())

    fun observeUser(email: String): Flow<UserEntity?> = userDao.observeByEmail(email.trim().lowercase())

    /** Punto 6/7: actualizar nombre y/o contraseña desde Perfil. */
    suspend fun updateProfile(email: String, nuevoNombre: String, nuevaPasswordRaw: String?): RegisterResult {
        val normalizedEmail = email.trim().lowercase()
        val current = userDao.findByEmail(normalizedEmail)
            ?: return RegisterResult(false, "Usuario no encontrado.")
        val updated = current.copy(
            nombre = nuevoNombre.trim(),
            passwordHash = if (nuevaPasswordRaw.isNullOrBlank()) current.passwordHash else PasswordUtil.hash(nuevaPasswordRaw),
            updatedAt = System.currentTimeMillis(),
            pendingSync = true
        )
        userDao.upsert(updated)
        val uploaded = FirebaseSync.pushUser(context, updated)
        if (uploaded) userDao.setPendingSync(normalizedEmail, false)
        return RegisterResult(true, if (uploaded) "Perfil actualizado y sincronizado." else "Perfil actualizado en el dispositivo. Pendiente de sincronizar.")
    }

    // ---------------- Repuestos (CRUD, punto 8) ----------------

    fun observeMisRepuestos(ownerEmail: String): Flow<List<RepuestoEntity>> =
        repuestoDao.observeByOwner(ownerEmail.trim().lowercase())

    fun observeAllRepuestos(): Flow<List<RepuestoEntity>> = repuestoDao.observeAll()

    fun observePendingCount(): Flow<Int> = repuestoDao.observePendingCount()

    /**
     * Aplica los cambios que llegan de Firestore (otros usuarios publicando/editando/eliminando).
     * Si hay un cambio local pendiente sobre el mismo producto, gana el local hasta que se suba.
     */
    suspend fun applyRemoteChanges(upserts: List<RepuestoEntity>, removedIds: List<String>) {
        upserts.forEach { remote ->
            val local = repuestoDao.findById(remote.id)
            if (local == null || !local.pendingSync) repuestoDao.upsert(remote)
        }
        removedIds.forEach { id ->
            val local = repuestoDao.findById(id)
            if (local != null && !local.pendingSync) repuestoDao.hardDelete(id)
        }
    }

    suspend fun getRepuesto(id: String): RepuestoEntity? = repuestoDao.findById(id)

    suspend fun saveRepuesto(
        id: String?,
        nombre: String,
        categoria: String,
        precio: Double,
        estado: String,
        descripcion: String,
        ownerEmail: String,
        fotos: List<String> = emptyList(),
        lat: Double? = null,
        lng: Double? = null,
        marca: String = "",
        modelo: String = "",
        lugar: String = ""
    ): Boolean {
        val ownerName = userDao.findByEmail(ownerEmail.trim().lowercase())?.nombre ?: ""
        val existing = id?.let { repuestoDao.findById(it) }
        val entity = (existing ?: RepuestoEntity(
            id = id ?: UUID.randomUUID().toString(),
            nombre = "", categoria = "", precio = 0.0, estado = "", descripcion = "", ownerEmail = ""
        )).copy(
            nombre = nombre.trim(),
            categoria = categoria,
            precio = precio,
            estado = estado,
            descripcion = descripcion.trim(),
            marca = marca.trim(),
            modelo = modelo.trim(),
            ownerEmail = ownerEmail.trim().lowercase(),
            ownerName = ownerName,
            fotos = fotos.take(ImageUtil.MAX_FOTOS).joinToString("|"),
            lat = lat,
            lng = lng,
            lugar = lugar,
            updatedAt = System.currentTimeMillis(),
            pendingSync = true
        )
        repuestoDao.upsert(entity)
        val uploaded = FirebaseSync.pushRepuesto(context, entity)
        if (uploaded) repuestoDao.setPendingSync(entity.id, false)
        return uploaded
    }

    /** Marca (o desmarca) una publicación como vendida; sale del Inicio pero sigue en "Mis anuncios". */
    suspend fun setVendido(id: String, vendido: Boolean): Boolean {
        val existing = repuestoDao.findById(id) ?: return false
        val updated = existing.copy(vendido = vendido, updatedAt = System.currentTimeMillis(), pendingSync = true)
        repuestoDao.upsert(updated)
        val uploaded = FirebaseSync.pushRepuesto(context, updated)
        if (uploaded) repuestoDao.setPendingSync(id, false)
        return uploaded
    }

    /** Cuenta una vista (solo cuando quien mira NO es el dueño). */
    suspend fun registerView(id: String) {
        repuestoDao.addView(id)
        FirebaseSync.incrementViews(context, id)
    }

    fun observeVendedor(ownerEmail: String): Flow<List<RepuestoEntity>> =
        repuestoDao.observeActiveByOwner(ownerEmail.trim().lowercase())

    // ---------------- Favoritos ----------------

    suspend fun isFavorito(email: String, id: String) = favoritoDao.count(email.trim().lowercase(), id) > 0

    /** Devuelve true si quedó como favorito. */
    suspend fun toggleFavorito(email: String, id: String): Boolean {
        val e = email.trim().lowercase()
        return if (favoritoDao.count(e, id) > 0) {
            favoritoDao.remove(e, id); false
        } else {
            favoritoDao.add(FavoritoEntity(e, id)); true
        }
    }

    fun observeFavoritos(email: String): Flow<List<RepuestoEntity>> =
        favoritoDao.observeFavoritos(email.trim().lowercase())

    // ---------------- Recuperar contraseña ----------------

    /**
     * Restablece la contraseña verificando correo + nombre completo registrado.
     * (Versión simplificada: en producción se enviaría un enlace al correo con Firebase Auth.)
     */
    suspend fun resetPassword(email: String, nombre: String, newPassword: String): RegisterResult {
        val e = email.trim().lowercase()
        var user = userDao.findByEmail(e)
        if (user == null) {
            FirebaseSync.fetchUser(context, e)?.let { userDao.upsert(it); user = it }
        }
        val u = user ?: return RegisterResult(false, "No existe una cuenta con ese correo.")
        if (!u.nombre.trim().equals(nombre.trim(), ignoreCase = true)) {
            return RegisterResult(false, "El nombre no coincide con el registrado en esa cuenta.")
        }
        val updated = u.copy(
            passwordHash = PasswordUtil.hash(newPassword),
            updatedAt = System.currentTimeMillis(),
            pendingSync = true
        )
        userDao.upsert(updated)
        val uploaded = FirebaseSync.pushUser(context, updated)
        if (uploaded) userDao.setPendingSync(e, false)
        return RegisterResult(true, "Contraseña actualizada. Ya puedes iniciar sesión.")
    }

    suspend fun deleteRepuesto(id: String) {
        val existing = repuestoDao.findById(id) ?: return
        val marked = existing.copy(deleted = true, updatedAt = System.currentTimeMillis(), pendingSync = true)
        repuestoDao.upsert(marked)
        val uploaded = FirebaseSync.pushRepuesto(context, marked)
        if (uploaded) repuestoDao.hardDelete(id)
    }

    // ---------------- Sincronización manual (punto 9) ----------------

    data class SyncResult(val usersSynced: Int, val repuestosSynced: Int, val stillPending: Int)

    suspend fun syncPendingChanges(): SyncResult {
        var usersSynced = 0
        var repuestosSynced = 0

        userDao.getPendingUsers().forEach { user ->
            if (FirebaseSync.pushUser(context, user)) {
                userDao.setPendingSync(user.email, false)
                usersSynced++
            }
        }
        repuestoDao.getPending().forEach { repuesto ->
            if (FirebaseSync.pushRepuesto(context, repuesto)) {
                if (repuesto.deleted) repuestoDao.hardDelete(repuesto.id)
                else repuestoDao.setPendingSync(repuesto.id, false)
                repuestosSynced++
            }
        }

        val stillPending = userDao.getPendingUsers().size + repuestoDao.getPending().size
        return SyncResult(usersSynced, repuestosSynced, stillPending)
    }
}
