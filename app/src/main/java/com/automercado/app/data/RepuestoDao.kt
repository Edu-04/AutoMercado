package com.automercado.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface RepuestoDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(repuesto: RepuestoEntity)

    /** Todos los productos publicados (de cualquier usuario): alimenta la pantalla principal. */
    @Query("SELECT * FROM repuestos WHERE deleted = 0 AND vendido = 0 ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<RepuestoEntity>>

    @Query("SELECT * FROM repuestos WHERE ownerEmail = :owner AND deleted = 0 ORDER BY updatedAt DESC")
    fun observeByOwner(owner: String): Flow<List<RepuestoEntity>>

    @Query("UPDATE repuestos SET vistas = vistas + 1 WHERE id = :id")
    suspend fun addView(id: String)

    /** Publicaciones de un vendedor que siguen disponibles (perfil del vendedor). */
    @Query("SELECT * FROM repuestos WHERE ownerEmail = :owner AND deleted = 0 AND vendido = 0 ORDER BY updatedAt DESC")
    fun observeActiveByOwner(owner: String): Flow<List<RepuestoEntity>>

    @Query("SELECT * FROM repuestos WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): RepuestoEntity?

    @Query("SELECT * FROM repuestos WHERE pendingSync = 1")
    suspend fun getPending(): List<RepuestoEntity>

    @Query("UPDATE repuestos SET pendingSync = :pending WHERE id = :id")
    suspend fun setPendingSync(id: String, pending: Boolean)

    @Query("DELETE FROM repuestos WHERE id = :id")
    suspend fun hardDelete(id: String)

    @Query("SELECT COUNT(*) FROM repuestos WHERE pendingSync = 1")
    fun observePendingCount(): Flow<Int>
}
