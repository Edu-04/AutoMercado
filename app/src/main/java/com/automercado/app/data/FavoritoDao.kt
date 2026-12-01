package com.automercado.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoritoDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(fav: FavoritoEntity)

    @Query("DELETE FROM favoritos WHERE userEmail = :email AND repuestoId = :id")
    suspend fun remove(email: String, id: String)

    @Query("SELECT COUNT(*) FROM favoritos WHERE userEmail = :email AND repuestoId = :id")
    suspend fun count(email: String, id: String): Int

    @Query(
        "SELECT r.* FROM repuestos r INNER JOIN favoritos f ON r.id = f.repuestoId " +
            "WHERE f.userEmail = :email AND r.deleted = 0 ORDER BY r.updatedAt DESC"
    )
    fun observeFavoritos(email: String): Flow<List<RepuestoEntity>>
}
